package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.DragonMoves;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LordMoves;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonFavour;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * How a True Dragon fights. On the ground it bites, sweeps its tail, breathes and leaps; from two thirds of its health it
 * also takes to the air, circling, calling its element down and swooping through, and comes down again. In the last third
 * it lets all of its element out at times: there is always a way to stand clear of that, and afterwards it lies spent. An
 * image of it only flies, about its friend and at their foes. What each dragon breathes, calls down and lets out is its own.
 */
abstract class DragonFight extends AreaFight {
    static final double ARENA = TrueDragon.ARENA;
    private static final int ON_GROUND = 400, IN_AIR = 460, SWOOP = 30, SWOOP_WARNING = 30;
    /** Ticks it takes to rise before it lets its element out. */
    static final int RISE = 40;

    private enum State { GROUND, AIR, SWOOPING, LANDING, GREAT, SPENT }

    final TrueDragon dragon;
    private final Vector3f colour;
    private State state = State.GROUND;
    /** Ticks in this state, until its next move, while a move holds it still, until the next great move, and how long that one takes. */
    private int time, wait, held, nextGreat = 200, great;
    private int phase = 1, idle, swoops;
    /** Ticks since it left the ground, swoops and all. */
    private int aloft;
    private double circling;
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
    private @Nullable LivingEntity target;

    DragonFight(TrueDragon dragon, float red, float green, float blue) {
        super(dragon, 14);
        this.dragon = dragon;
        colour = new Vector3f(red, green, blue);
    }

    static DragonFight of(TrueDragon dragon) {
        return switch (dragon.kind()) {
            case STORM -> new StormFight(dragon);
            case FROST -> new FrostFight(dragon);
            case FLAME -> new FlameFight(dragon);
            case STAR -> new StarFight(dragon);
        };
    }

    // ---- each dragon's own ------------------------------------------------------------------------------------------

    /** Where its breath will go, shown for a moment. */
    abstract void aim(ServerLevel level, Vec3 floor, double way);

    /** Its breath, each tick: seen, and what it strikes. */
    abstract void breath(ServerLevel level, Vec3 floor, double way, int tick);

    /** From the air it calls its element down, on its target and about those it fights. */
    abstract void callDown(ServerLevel level, int count);

    /** It lets all of its element out, {@link #RISE} ticks from now. @return how many ticks that takes in all */
    abstract int letOut(ServerLevel level);

    /** What a blow of it does besides hurting. */
    abstract void touch(LivingEntity e);

    // ---- its course ------------------------------------------------------------------------------------------------

    void begin() {
        phase = 1;
        nextGreat = 200;
        turnTo(State.GROUND);
    }

    /** It is in the air from the start. */
    void fly() {
        turnTo(State.AIR);
    }

    private void turnTo(State now) {
        state = now;
        time = 0;
        held = 0;
        wait = now == State.AIR ? 40 : 20;
        dragon.pose(switch (now) {
            case GROUND -> TrueDragon.Pose.STANDING;
            case SPENT -> TrueDragon.Pose.SPENT;
            default -> TrueDragon.Pose.FLYING;
        });
    }

    @Override
    void stop() {
        super.stop();
        target = null;
        idle = 0;
    }

    void tick(ServerLevel level) {
        if (dragon.tickCount % 20 == 0 || target == null || !target.isAlive()) choose(level);
        if (target == null && !dragon.image() && ++idle > 200) {
            dragon.calm();
            return;
        }
        if (target != null) {
            idle = 0;
            dragon.getLookControl().setLookAt(target, 10, 40);
            if (!dragon.image()) grow(level);
        }
        run();
        time++;
        aloft++;
        switch (state) {
            case GROUND -> ground(level);
            case AIR -> air(level);
            case SWOOPING -> swooping(level);
            case LANDING -> landing(level);
            case GREAT -> great(level);
            case SPENT -> spent(level);
        }
    }

    private void grow(ServerLevel level) {
        int now = LordMoves.phase(dragon.getHealth(), dragon.getMaxHealth(), phase);
        if (now == phase) return;
        phase = now;
        dragon.playSound(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.8F);
        tell(level, now == 3 ? "phase.3." + dragon.kind().getSerializedName() : "phase." + now);
    }

    // ---- whom ------------------------------------------------------------------------------------------------------

    /**
     * Everyone it fights: who struck it, and players on its floor who aren't its friends. An image: what is after its
     * friend, or is an enemy to people and struck by them.
     */
    @Override
    List<LivingEntity> foes(ServerLevel level) {
        Vec3 middle = middle();
        ServerPlayer friend = dragon.friend();
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(ARENA + 16, 40, ARENA + 16), e -> {
            if (e == dragon || !e.isAlive() || !EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e)) return false;
            if (dragon.image()) {
                if (friend == null || e instanceof Player || e instanceof TrueDragon || Tracking.owner(e) != null || friend.isAlliedTo(e)) return false;
                return e instanceof Mob m && m.getTarget() == friend || e == friend.getLastHurtMob() && e instanceof Enemy;
            }
            return dragon.angeredBy(e) || e instanceof ServerPlayer p && p.distanceToSqr(middle) < ARENA * ARENA && !DragonFavour.favoured(p, dragon.kind());
        });
    }

    final Vec3 middle() {
        ServerPlayer friend = dragon.friend();
        return friend == null ? dragon.home() : friend.position();
    }

    private void choose(ServerLevel level) {
        List<LivingEntity> foes = foes(level);
        dragon.crowd((int) foes.stream().filter(e -> e instanceof Player).count());
        if (target != null && foes.contains(target) && dragon.getRandom().nextInt(6) != 0) return;
        target = null;
        for (LivingEntity e : foes) if (target == null || e.distanceToSqr(dragon) < target.distanceToSqr(dragon)) target = e;
    }

    // ---- on the ground ---------------------------------------------------------------------------------------------

    private void ground(ServerLevel level) {
        Vec3 floor = new Vec3(dragon.getX(), dragon.home().y, dragon.getZ());
        if (held > 0) {
            held--;
            dragon.go(floor, 0.5);
            return;
        }
        if (target == null) {
            dragon.go(dragon.home(), 0.35);
            return;
        }
        if (nextGreat > 0) nextGreat--;
        if (phase == 3 && nextGreat == 0) {
            rise(level);
            return;
        }
        if (phase >= 2 && time > ON_GROUND) {
            dragon.playSound(SoundEvents.ENDER_DRAGON_FLAP, 5, 0.5F);
            aloft = 0;
            turnTo(State.AIR);
            return;
        }
        double toward = angle(target), away = flat(target.position()).distanceTo(flat(dragon.position()));
        dragon.face(toward, 0.09);
        Vec3 there = inside(flat(target.position()), ARENA - 3).add(0, floor.y, 0);
        dragon.go(away > 6 ? there : floor, phase == 3 ? 0.42 : 0.34);
        if (--wait > 0) return;
        boolean front = DragonMoves.inCone(target.getX(), target.getZ(), dragon.getX(), dragon.getZ(), dragon.facing(), 9, 0.9);
        boolean behind = foes(level).stream().anyMatch(e -> near(e, floor) && DragonMoves.inCone(e.getX(), e.getZ(), dragon.getX(), dragon.getZ(), dragon.facing() + Math.PI, 11, 1.3));
        if (behind && dragon.getRandom().nextInt(3) != 0) tail(level, floor);
        else if (front) bite(level, floor);
        else if (away > 9 && dragon.getRandom().nextBoolean()) breathe(level, floor);
        else if (away > 9) leap(level);
        else return;
        wait = phase == 3 ? 14 : 24;
    }

    private void bite(ServerLevel level, Vec3 floor) {
        held = TrueDragon.BITE_TICKS;
        level.broadcastEntityEvent(dragon, TrueDragon.BITE);
        double way = dragon.facing();
        start(tick -> {
            if (tick < 10) return false;
            dragon.playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.6F);
            hit(level, 1.0F, floor, e -> DragonMoves.inCone(e.getX(), e.getZ(), dragon.getX(), dragon.getZ(), way, 9.5, 0.7));
            return true;
        });
    }

    /** Everything behind it is swept away. */
    private void tail(ServerLevel level, Vec3 floor) {
        held = TrueDragon.TAIL_TICKS;
        level.broadcastEntityEvent(dragon, TrueDragon.TAIL);
        double back = dragon.facing() + Math.PI;
        start(tick -> {
            if (tick % 4 == 0) for (double a = -1.4; a <= 1.4; a += 0.14) mark(level, floor, floor.x + Math.cos(back + a) * 11, floor.z + Math.sin(back + a) * 11, 1.2F);
            if (tick < 14) return false;
            dragon.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 4, 0.5F);
            for (LivingEntity e : hit(level, 0.7F, floor, e -> DragonMoves.inCone(e.getX(), e.getZ(), floor.x, floor.z, back, 11.5, 1.4)))
                push(e, new Vec3(Math.cos(back) * 1.3, 0.5, Math.sin(back) * 1.3));
            return true;
        });
    }

    /** Its breath follows its target, slower than one runs. */
    private void breathe(ServerLevel level, Vec3 floor) {
        held = TrueDragon.BREATH_TICKS;
        level.broadcastEntityEvent(dragon, TrueDragon.BREATH);
        dragon.playSound(SoundEvents.ENDER_DRAGON_GROWL, 5, 1.4F);
        double[] way = {angle(target)};
        start(tick -> {
            if (target != null) way[0] = DragonMoves.turn(way[0], angle(target), tick < WARNING ? 0.05 : 0.022);
            dragon.face(way[0], 0.1);
            if (tick >= WARNING) breath(level, floor, way[0], tick - WARNING);
            else if (tick % 5 == 0) aim(level, floor, way[0]);
            return tick >= TrueDragon.BREATH_TICKS;
        });
    }

    /** Its element along its breath, {@code spread} wide. */
    final void stream(ServerLevel level, Vec3 floor, double way, double length, double spread) {
        for (double d = 5; d < length; d += 0.7)
            level.sendParticles(mote(), floor.x + Math.cos(way) * d, floor.y + Math.max(0.6, 5 - d * 0.35), floor.z + Math.sin(way) * d, 2, spread, 0.25, spread, 0.02);
    }

    private void leap(ServerLevel level) {
        dragon.playSound(SoundEvents.ENDER_DRAGON_FLAP, 5, 0.8F);
        land(target.position());
    }

    // ---- in the air ------------------------------------------------------------------------------------------------

    private void air(ServerLevel level) {
        Vec3 middle = middle();
        circling += 0.035;
        Vec3 next = middle.add(Math.cos(circling) * 18, TrueDragon.ALOFT, Math.sin(circling) * 18);
        dragon.face(Math.atan2(next.z - dragon.getZ(), next.x - dragon.getX()), 0.12);
        dragon.go(next, 0.95);
        if (target == null) return;
        if (!dragon.image() && aloft > IN_AIR) {
            land(target.position());
            return;
        }
        if (--wait > 0) return;
        if (++swoops % 3 == 0) {
            swoop(level);
            return;
        }
        wait = 45;
        callDown(level, dragon.image() || phase == 2 ? 4 : 6);
    }

    /** Where to strike from above: its target first, then places about those it fights. */
    final List<Vec3> marks(ServerLevel level, int count) {
        List<LivingEntity> foes = foes(level);
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            LivingEntity e = i == 0 || foes.isEmpty() ? target : foes.get(dragon.getRandom().nextInt(foes.size()));
            double off = i == 0 ? 0 : 2 + dragon.getRandom().nextDouble() * 5, a = dragon.getRandom().nextDouble() * Math.PI * 2;
            out.add(ground(level, e.position().add(Math.cos(a) * off, 0, Math.sin(a) * off)));
        }
        return out;
    }

    /** Something falls there while the warning is shown. */
    final void falls(ServerLevel level, Vec3 on, ParticleOptions what) {
        start(tick -> {
            double up = 16.0 * (WARNING - tick) / WARNING;
            level.sendParticles(what, on.x, on.y + up, on.z, 6, 0.25, 0.4, 0.25, 0.01);
            return tick >= WARNING;
        });
    }

    private void swoop(ServerLevel level) {
        turnTo(State.SWOOPING);
        from = dragon.position();
        Vec3 way = flat(target.position().subtract(from)).normalize();
        if (way.lengthSqr() < 0.1) way = new Vec3(Math.cos(dragon.facing()), 0, Math.sin(dragon.facing()));
        to = target.position().add(way.scale(flat(target.position().subtract(from)).length()));
        to = new Vec3(to.x, target.getY(), to.z);
        dragon.playSound(SoundEvents.ENDER_DRAGON_GROWL, 5, 1.1F);
        double angle = Math.atan2(way.z, way.x), length = flat(to.subtract(from)).length();
        Vec3 line = new Vec3(from.x, to.y, from.z), side = new Vec3(-way.z, 0, way.x);
        Set<UUID> struck = new HashSet<>();
        start(tick -> {
            if (tick < SWOOP_WARNING) {
                if (tick % 6 == 0) for (int s = -1; s <= 1; s++) ray(level, line.add(side.scale(s * 3)), angle, length, 1.1F);
                return false;
            }
            for (LivingEntity e : foes(level)) {
                if (struck.contains(e.getUUID()) || flat(e.position()).distanceTo(flat(dragon.position())) > 4 || Math.abs(e.getY() - dragon.getY()) > 5) continue;
                struck.add(e.getUUID());
                if (strike(e, 0.9F)) push(e, new Vec3(Math.cos(angle) * 0.9, 0.7, Math.sin(angle) * 0.9));
            }
            return tick >= SWOOP_WARNING + SWOOP;
        });
    }

    private void swooping(ServerLevel level) {
        dragon.face(Math.atan2(to.z - from.z, to.x - from.x), 0.2);
        if (time < SWOOP_WARNING) {
            dragon.go(from, 0.5);
            return;
        }
        double t = Math.min(1, (time - SWOOP_WARNING) / (double) SWOOP);
        dragon.go(new Vec3(from.x + (to.x - from.x) * t, DragonMoves.dive(t, from.y, to.y + 0.6), from.z + (to.z - from.z) * t), 4);
        if (t < 1) return;
        circling = Math.atan2(dragon.getZ() - middle().z, dragon.getX() - middle().x);
        turnTo(State.AIR);
    }

    /** It comes down on a place, from wherever it is. */
    private void land(Vec3 on) {
        from = dragon.position();
        to = inside(flat(on), ARENA - 4).add(0, dragon.home().y, 0);
        turnTo(State.LANDING);
    }

    private void landing(ServerLevel level) {
        int down = 32;
        if (time % 5 == 0) ring(level, to, 5.5, 1.3F);
        dragon.face(Math.atan2(to.z - dragon.getZ(), to.x - dragon.getX()), 0.15);
        double t = Math.min(1, time / (double) down);
        dragon.go(from.lerp(to, t).add(0, Math.sin(t * Math.PI) * 5, 0), 4);
        if (time < down + 2) return;
        dragon.playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.6F);
        fill(level, to, 6, 80, 0.8);
        for (LivingEntity e : hit(level, 0.9F, to, e -> LordMoves.inDisc(e.getX(), e.getZ(), to.x, to.z, 6)))
            push(e, flat(e.position().subtract(to)).normalize().scale(0.9).add(0, 0.5, 0));
        turnTo(State.GROUND);
    }

    // ---- all of its element ----------------------------------------------------------------------------------------

    private void rise(ServerLevel level) {
        turnTo(State.GREAT);
        tell(level, "great." + dragon.kind().getSerializedName());
        dragon.playSound(SoundEvents.ENDER_DRAGON_GROWL, 8, 0.5F);
        great = letOut(level);
    }

    private void great(ServerLevel level) {
        dragon.go(dragon.home().add(0, TrueDragon.ALOFT + 4, 0), 0.7);
        dragon.face(dragon.facing() + 1, 0.04);
        if (time <= great + 5) return;
        nextGreat = RacesConfig.LORD_BIG_MOVE.get() * 20;
        turnTo(State.SPENT);
    }

    /** It lies where it fell, and strikes nobody. */
    private void spent(ServerLevel level) {
        dragon.go(dragon.home(), 0.9);
        if (time % 10 == 0) level.sendParticles(ParticleTypes.CLOUD, dragon.getX(), dragon.getY() + 3, dragon.getZ(), 6, 1.5, 0.6, 1.5, 0.01);
        if (time > 25 + RacesConfig.LORD_REST.get() * 20) turnTo(State.GROUND);
    }

    // ---- hitting and showing ---------------------------------------------------------------------------------------

    @Override
    boolean strike(LivingEntity e, float share) {
        ServerPlayer friend = dragon.friend();
        DamageSource source = friend == null ? dragon.damageSources().mobAttack(dragon) : dragon.damageSources().indirectMagic(dragon, friend);
        boolean hurt = e.hurt(source, (float) dragon.getAttributeValue(Attributes.ATTACK_DAMAGE) * share);
        if (hurt) touch(e);
        return hurt;
    }

    private void tell(ServerLevel level, String what) {
        Component text = Component.translatable("message.tensura_anotherworld.dragon." + what, dragon.getDisplayName()).withStyle(ChatFormatting.AQUA);
        for (ServerPlayer p : level.players()) if (p.position().distanceToSqr(dragon.home()) < 48 * 48) p.displayClientMessage(text, true);
    }

    @Override
    DustParticleOptions dust(float size) {
        return new DustParticleOptions(colour, size);
    }

    @Override
    ParticleOptions mote() {
        return dragon.kind().mote();
    }

    private double angle(LivingEntity e) {
        return Math.atan2(e.getZ() - dragon.getZ(), e.getX() - dragon.getX());
    }

    static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0, v.z);
    }

    /** A place (height 0) kept within {@code r} of its cradle. */
    private Vec3 inside(Vec3 at, double r) {
        Vec3 home = flat(dragon.home()), off = at.subtract(home);
        return off.length() <= r ? at : home.add(off.normalize().scale(r));
    }
}
