package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LordMoves;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * How an elemental lord fights besides its blows. Above two thirds of its health it also strikes from afar; to one
 * third the arena joins in and two greater elementals come; then it is faster and has one big move, announced, after
 * which it rests. Every attack shows its area about a second ahead. Nothing here changes a block: the lava, the water
 * and the pillars are only seen and felt.
 */
final class LordFight extends AreaFight {
    private static final ResourceLocation CROWD = Races.id("lord_crowd"), LAST = Races.id("lord_last_phase");
    /** How far it looks for those it fights, and how far up and down an attack reaches. */
    private static final double RANGE = 40, REACH = 10;
    private static final int BIG_WARNING = 60;

    /** Where a player was when it last moved a few blocks, and when. */
    private record Stand(Vec3 at, int since) {
    }

    private final ElementalLord lord;
    private final Map<UUID, Stand> stands = new HashMap<>();
    private int phase = 1;
    private int nextShot = 60, nextArena = 60, nextBig = 100, still, rest, idle;

    LordFight(ElementalLord lord) {
        super(lord, REACH);
        this.lord = lord;
    }

    int phase() {
        return phase;
    }

    void load(int saved) {
        phase = Mth.clamp(saved, 1, 3);
    }

    /** It gathers itself for its big move, or rests after it: it stands and strikes nobody. */
    boolean stands() {
        return still > 0 || rest > 0;
    }

    /** Whatever it was doing ends (it made an offer, or nobody fights it). */
    @Override
    void stop() {
        super.stop();
        still = 0;
        rest = 0;
    }

    void tick(ServerLevel level) {
        LivingEntity target = lord.getTarget();
        if (target == null || !target.isAlive()) {
            if (++idle > 100) stop();
            run();
            if (idle % 20 == 0) crowd(level);
            return;
        }
        idle = 0;
        if (lord.tickCount % 20 == 0) crowd(level);
        int now = LordMoves.phase(lord.getHealth(), lord.getMaxHealth(), phase);
        if (now != phase) enter(level, now, target);
        if (now == 3) hurry();
        run();
        if (still > 0 && --still == 0) rest = lord.affinity() == Affinity.DARKNESS ? 0 : RacesConfig.LORD_REST.get() * 20;   // resting would tell it from its copies
        else if (rest > 0) rest--;
        if (stands()) {
            lord.getNavigation().stop();
            lord.setDeltaMovement(lord.getDeltaMovement().scale(0.5));
            if (rest % 10 == 5) level.sendParticles(ParticleTypes.CLOUD, lord.getX(), lord.getY() + 1, lord.getZ(), 4, 0.5, 0.6, 0.5, 0.01);
            return;
        }
        if (--nextShot <= 0) {
            nextShot = phase == 3 ? 45 : 70;
            shoot(level, standing(level, target));
        }
        if (phase >= 2 && --nextArena <= 0) {
            nextArena = phase == 3 ? 140 : 180;
            arena(level, target);
        }
        if (phase == 3 && --nextBig <= 0) {
            nextBig = RacesConfig.LORD_BIG_MOVE.get() * 20;
            big(level, target);
        }
    }

    // ---- the fight's course ----------------------------------------------------------------------------------------

    /** Everyone it fights: players, what it is after, and all that is after it (a nation's fighters). */
    @Override
    List<LivingEntity> foes(ServerLevel level) {
        return level.getEntitiesOfClass(LivingEntity.class, lord.getBoundingBox().inflate(RANGE), e -> e != lord && e.isAlive()
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e) && (e instanceof Player || e == lord.getTarget() || e instanceof Mob m && m.getTarget() == lord));
    }

    /** Its health grows with each player who joins, its share of it staying the same; it only shrinks again once nobody fights it. */
    private void crowd(ServerLevel level) {
        AttributeInstance health = lord.getAttribute(Attributes.MAX_HEALTH);
        double more = LordMoves.crowd((int) foes(level).stream().filter(e -> e instanceof Player).count(), RacesConfig.LORD_CROWD.get());
        AttributeModifier was = health.getModifier(CROWD);
        double had = was == null ? 0 : was.amount();
        if (more == had || more < had && idle < 200) return;
        float share = lord.getHealth() / lord.getMaxHealth();
        health.removeModifier(CROWD);
        if (more > 0) health.addPermanentModifier(new AttributeModifier(CROWD, more, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        lord.setHealth(share * lord.getMaxHealth());
    }

    private void enter(ServerLevel level, int now, LivingEntity target) {
        boolean helped = phase >= 2;
        phase = now;
        lord.playSound(SoundEvents.WARDEN_ROAR, 3.0F, 1.4F);
        level.sendParticles(dust(2.5F), lord.getX(), lord.getY() + 1, lord.getZ(), 80, 1.5, 1.5, 1.5, 0);
        tell(level, "phase." + now);
        if (helped) return;
        for (int side = -1; side <= 1; side += 2) {
            ElementalEntity helper = RacesEntities.ELEMENTAL.get().create(level);
            if (helper == null) continue;
            helper.become(lord.affinity(), 3);
            helper.moveTo(lord.getX() + side * 3, lord.getY() + 0.5, lord.getZ(), lord.getYRot(), 0);
            if (!level.noCollision(helper)) helper.moveTo(lord.position());
            level.addFreshEntity(helper);
            helper.setTarget(target);
        }
    }

    private void hurry() {
        for (var speed : List.of(Attributes.FLYING_SPEED, Attributes.MOVEMENT_SPEED)) {
            AttributeInstance i = lord.getAttribute(speed);
            if (i != null && !i.hasModifier(LAST)) i.addTransientModifier(new AttributeModifier(LAST, 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /** Whom to strike from afar: a player who has stood in one place for three seconds, or else its target. */
    private LivingEntity standing(ServerLevel level, LivingEntity target) {
        LivingEntity out = target;
        Set<UUID> here = new HashSet<>();
        for (LivingEntity e : foes(level)) {
            if (!(e instanceof Player)) continue;
            here.add(e.getUUID());
            Stand s = stands.get(e.getUUID());
            if (s == null || s.at().distanceToSqr(e.position()) > 9) stands.put(e.getUUID(), new Stand(e.position(), lord.tickCount));
            else if (lord.tickCount - s.since() > 60) out = e;
        }
        stands.keySet().retainAll(here);
        return out;
    }

    // ---- from afar -------------------------------------------------------------------------------------------------

    private void shoot(ServerLevel level, LivingEntity at) {
        Vec3 aim = at.getBoundingBox().getCenter();
        switch (lord.affinity()) {
            case FLAME -> fan(level, aim, 3, 0.22, 0.9, null);
            case WIND -> fan(level, aim, 5, 0.3, 1.3, null);
            case DARKNESS -> fan(level, aim, 3, 0.9, 0.35, at);
            case WATER -> beam(level, aim, 1.2, 24);
            case LIGHT -> beam(level, aim, 1.6, 30);
            case EARTH -> burst(level, at.position(), 3, 0.7F, SoundEvents.STONE_BREAK);
            case SPACE -> burst(level, at.position().subtract(Vec3.directionFromRotation(0, at.getYHeadRot()).scale(1.5)), 2.2, 0.7F, SoundEvents.ENDERMAN_TELEPORT);
        }
    }

    /** Bolts side by side; {@code seek}: they turn after it, slowly, and fade after some seconds. */
    private void fan(ServerLevel level, Vec3 aim, int count, double spread, double speed, @Nullable LivingEntity seek) {
        Vec3 from = lord.position().add(0, 1.5, 0), straight = aim.subtract(from).normalize();
        for (int i = 0; i < count; i++) {
            Vec3 dir = straight.yRot((float) ((i - (count - 1) / 2.0) * spread));
            Vec3[] now = {from, dir};
            start(tick -> {
                if (tick < WARNING) {
                    if (tick % 5 == 0) for (int k = 1; k <= 8; k++) dot(level, from.add(dir.scale(k * (seek == null ? 1.6 : 0.4))), 0.8F);
                    return false;
                }
                if (tick == WARNING) lord.playSound(SoundEvents.BLAZE_SHOOT, 1.5F, 1.0F);
                if (seek != null && seek.isAlive()) {
                    Vec3 want = seek.getBoundingBox().getCenter().subtract(now[0]).normalize();
                    now[1] = now[1].scale(0.88).add(want.scale(0.12)).normalize();
                }
                Vec3 next = now[0].add(now[1].scale(speed));
                if (level.clip(new ClipContext(now[0], next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, lord)).getType() != HitResult.Type.MISS) return true;
                for (LivingEntity e : foes(level)) {
                    if (e.getBoundingBox().inflate(0.4).contains(next) || e.getBoundingBox().inflate(0.4).clip(now[0], next).isPresent()) {
                        strike(e, 0.6F);
                        return true;
                    }
                }
                now[0] = next;
                level.sendParticles(mote(), next.x, next.y, next.z, 3, 0.1, 0.1, 0.1, 0.01);
                dot(level, next, 1.5F);
                return tick > WARNING + (seek == null ? 40 : 120);
            });
        }
    }

    /** A straight ray that goes through everyone, but not through walls. */
    private void beam(ServerLevel level, Vec3 aim, double width, double length) {
        Vec3 from = lord.position().add(0, 1.5, 0), dir = aim.subtract(from).normalize();
        Vec3 end = level.clip(new ClipContext(from, from.add(dir.scale(length)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, lord)).getLocation();
        double reach = end.distanceTo(from);
        start(tick -> {
            if (tick < WARNING) {
                if (tick % 5 == 0) for (double d = 1; d < reach; d += 1.2) dot(level, from.add(dir.scale(d)), 0.7F);
                return false;
            }
            lord.playSound(SoundEvents.GUARDIAN_ATTACK, 1.5F, 1.3F);
            for (double d = 1; d < reach; d += 0.6) {
                Vec3 p = from.add(dir.scale(d));
                level.sendParticles(mote(), p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.02);
            }
            for (LivingEntity e : foes(level)) {
                var box = e.getBoundingBox().inflate(width / 2);
                if (box.contains(from) || box.clip(from, end).isPresent()) strike(e, 0.7F);
            }
            return true;
        });
    }

    // ---- the arena -------------------------------------------------------------------------------------------------

    private void arena(ServerLevel level, LivingEntity target) {
        Vec3 here = ground(level, lord.position());
        switch (lord.affinity()) {
            case FLAME -> spots(level, target, 4, 2.2, (e, on) -> strike(e, 0.25F));
            case WATER -> patch(level, here, 14, 120, (e, on) -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), lord));
            case WIND -> spots(level, target, 4, 2.5, (e, on) -> push(e, new Vec3(0, 1.0, 0)));
            case EARTH -> {
                for (Vec3 at : places(level, target, 5)) burst(level, at, 1.8, 0.4F, SoundEvents.DEEPSLATE_BREAK);
            }
            case SPACE -> patch(level, here, 12, 100, (e, on) -> e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 15, 0), lord));
            case LIGHT -> spots(level, target, 5, 2, (e, on) -> {
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0), lord);
                strike(e, 0.2F);
            });
            case DARKNESS -> patch(level, here, 24, 140, (e, on) -> e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0), lord));
        }
    }

    /** Under its target first, then around those it fights. */
    private List<Vec3> places(ServerLevel level, LivingEntity target, int count) {
        List<LivingEntity> foes = foes(level);
        List<Vec3> out = new ArrayList<>(List.of(target.position()));
        while (out.size() < count) {
            LivingEntity e = foes.isEmpty() ? target : foes.get(lord.getRandom().nextInt(foes.size()));
            double off = 2.5 + lord.getRandom().nextDouble() * 5, a = lord.getRandom().nextDouble() * Math.PI * 2;
            out.add(e.position().add(Math.cos(a) * off, 0, Math.sin(a) * off));
        }
        return out;
    }

    private void spots(ServerLevel level, LivingEntity target, int count, double r, Touch touch) {
        for (Vec3 at : places(level, target, count)) patch(level, ground(level, at), r, 100, touch);
    }

    // ---- the big moves ---------------------------------------------------------------------------------------------

    private void big(ServerLevel level, LivingEntity target) {
        Vec3 on = ground(level, lord.position()), mark = ground(level, target.position());
        double toward = Math.atan2(mark.z - on.z, mark.x - on.x);
        tell(level, "big." + lord.affinity().getSerializedName());
        lord.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3.0F, 0.8F);
        switch (lord.affinity()) {
            case FLAME -> {                                                           // a ring closes in; beside the lord it stops
                double far = 18, stop = 4;
                move(60, tick -> {
                    if (tick % 5 != 0) return;
                    ring(level, on, far, 1.0F);
                    ring(level, on, stop, 0.6F);
                }, tick -> {
                    double r = LordMoves.between(far, stop, tick, 60);
                    if (tick % 2 == 0) ring(level, on, r, 2.0F);
                    hit(level, 1.4F, on, e -> LordMoves.onRing(e.getX(), e.getZ(), on.x, on.z, r, 2));
                });
            }
            case WATER -> {                                                           // a wave with one gap
                double width = 26, gap = (lord.getRandom().nextDouble() - 0.5) * 14, hole = 5;
                move(50, tick -> {
                    if (tick % 5 == 0) wave(level, on, toward, -16 + tick % 30, width, gap, hole, 0.8F);
                }, tick -> {
                    double at = LordMoves.between(-16, 20, tick, 50);
                    wave(level, on, toward, at, width, gap, hole, 2.0F);
                    for (LivingEntity e : hit(level, 1.4F, on, e -> LordMoves.inWave(e.getX(), e.getZ(), on.x, on.z, toward, at, width, gap, hole)))
                        push(e, new Vec3(Math.cos(toward) * 0.9, 0.35, Math.sin(toward) * 0.9));
                });
            }
            case WIND -> move(80, tick -> {                                           // pulled in, then thrown out
                if (tick % 5 == 0) ring(level, on, 7, 1.0F);
            }, tick -> {
                if (tick % 5 == 0) {
                    ring(level, on, 18 - tick % 20 * 0.55, 1.4F);
                    ring(level, on, 7, 1.0F);
                }
                if (tick % 2 == 0) {
                    for (LivingEntity e : foes(level)) {
                        Vec3 in = on.subtract(e.position()).multiply(1, 0, 1);
                        if (near(e, on) && in.length() < 18 && in.length() > 1.5) push(e, in.normalize().scale(0.11));
                    }
                }
                if (tick < 80) return;
                fill(level, on, 7, 80, 1.5);
                for (LivingEntity e : hit(level, 1.4F, on, e -> LordMoves.inDisc(e.getX(), e.getZ(), on.x, on.z, 7)))
                    push(e, e.position().subtract(on).multiply(1, 0, 1).normalize().scale(1.2).add(0, 0.6, 0));
            });
            case EARTH -> move(60, tick -> {                                          // three shocks along the ground
                if (tick % 5 == 0) ring(level, on, 20, 1.0F);
            }, tick -> {
                if (tick % 20 == 12) for (int r = 3; r <= 20; r += 6) ring(level, on, r, 0.8F);    // a moment before each
                if (tick % 20 != 0 || tick == 0) return;
                lord.playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 0.6F);
                fill(level, on, 20, 120, 0.4);
                hit(level, 0.9F, on, e -> e.onGround() && LordMoves.inDisc(e.getX(), e.getZ(), on.x, on.z, 20));
            });
            case SPACE -> move(20, tick -> {                                          // where the target stood, everything falls in
                if (tick % 5 != 0) return;
                ring(level, mark, 7, 1.2F);
                ring(level, mark, 7 * (1 - tick / (double) BIG_WARNING), 0.8F);
            }, tick -> {
                if (tick != 0) return;
                lord.playSound(SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 1.6F);
                fill(level, mark, 7, 120, 2);
                hit(level, 1.8F, mark, e -> LordMoves.inDisc(e.getX(), e.getZ(), mark.x, mark.z, 7));
            });
            case LIGHT -> {                                                           // a ray goes round, starting opposite its target
                double from = toward + Math.PI, turn = (lord.getRandom().nextBoolean() ? 1 : -1) * Math.PI * 1.75;
                move(120, tick -> {                                                   // the warning leans the way it will turn
                    if (tick % 5 == 0) ray(level, on, from + turn * 0.05 * (tick % 20) / 20, 20, 0.8F);
                }, tick -> {
                    double a = LordMoves.between(from, from + turn, tick, 120);
                    if (tick % 2 == 0) ray(level, on, a, 20, 1.8F);
                    hit(level, 1.2F, on, e -> LordMoves.onBeam(e.getX(), e.getZ(), on.x, on.z, a, 20, 1.6));
                });
            }
            case DARKNESS -> move(1, tick -> {                                        // copies of itself, one real
                if (tick % 5 == 0) level.sendParticles(ParticleTypes.LARGE_SMOKE, on.x, on.y + 1, on.z, 30, 3, 1, 3, 0.02);
            }, tick -> {
                if (tick == 0) lord.split(level, target);
            });
        }
    }

    /** A big move: announced for three seconds, then {@code ticks} long, the lord standing all the while. */
    private void move(int ticks, IntConsumer warning, IntConsumer then) {
        still = BIG_WARNING + ticks;
        start(tick -> {
            if (tick < BIG_WARNING) warning.accept(tick);
            else then.accept(tick - BIG_WARNING);
            return tick >= BIG_WARNING + ticks;
        });
    }

    // ---- hitting and showing ---------------------------------------------------------------------------------------

    @Override
    boolean strike(LivingEntity e, float share) {
        boolean hurt = e.hurt(lord.damageSources().mobAttack(lord), (float) lord.getAttributeValue(Attributes.ATTACK_DAMAGE) * share);
        if (hurt) ElementalEntity.strikeWith(lord, lord.affinity(), e, 1);
        return hurt;
    }

    private void tell(ServerLevel level, String what) {
        Component text = Component.translatable("message.tensura_anotherworld.lord." + what, lord.getDisplayName()).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(lord) < RANGE * RANGE) p.displayClientMessage(text, true);
    }

    @Override
    DustParticleOptions dust(float size) {
        Vector3f colour = switch (lord.affinity()) {
            case FLAME -> new Vector3f(1.0F, 0.4F, 0.1F);
            case WATER -> new Vector3f(0.2F, 0.5F, 1.0F);
            case WIND -> new Vector3f(0.6F, 1.0F, 0.7F);
            case EARTH -> new Vector3f(0.65F, 0.45F, 0.25F);
            case SPACE -> new Vector3f(0.65F, 0.3F, 1.0F);
            case LIGHT -> new Vector3f(1.0F, 0.95F, 0.6F);
            case DARKNESS -> new Vector3f(0.35F, 0.05F, 0.4F);
        };
        return new DustParticleOptions(colour, size);
    }

    @Override
    ParticleOptions mote() {
        return switch (lord.affinity()) {
            case FLAME -> ParticleTypes.FLAME;
            case WATER -> ParticleTypes.SPLASH;
            case WIND -> ParticleTypes.CLOUD;
            case EARTH -> ParticleTypes.CAMPFIRE_COSY_SMOKE;
            case SPACE -> ParticleTypes.PORTAL;
            case LIGHT -> ParticleTypes.END_ROD;
            case DARKNESS -> ParticleTypes.SMOKE;
        };
    }

    private void wave(ServerLevel level, Vec3 on, double angle, double at, double width, double gap, double hole, float size) {
        for (double s = -width / 2; s <= width / 2; s += 0.8) {
            if (Math.abs(s - gap) <= hole / 2) continue;
            mark(level, on, on.x + Math.cos(angle) * at - Math.sin(angle) * s, on.z + Math.sin(angle) * at + Math.cos(angle) * s, size);
        }
    }
}
