package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.KeyPower;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Allies;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The race abilities of the beasts, insectars, dryads and kobolds: what each does, its numbers from data. */
public final class KeyPowers {
    private static final DataRegistry<KeyPower> DATA = new DataRegistry<>(Races.MOD_ID, "races/ability", "race ability", KeyPower.CODEC);
    private static final String USED_AT = "tensura_anotherworld:ability_at", KEPT = "tensura_anotherworld:kept_ability";

    private KeyPowers() {
    }

    public static void register() {
        DATA.listen();
    }

    /** A race whose ability stays with it into Tensura's stages (which have none): remembered on the race itself. */
    static void remember(ManasRaceInstance instance, Spec spec) {
        CompoundTag tag = instance.getOrCreateTag();
        if (spec.ability.kept) {
            tag.putString(KEPT, spec.ability.name());
            instance.markDirty();
        } else if (tag.contains(KEPT)) {
            tag.remove(KEPT);
            instance.markDirty();
        }
    }

    /** The key pressed as a race of Tensura's: a Beast Lord still has the ability of the beast it was, grown a stage. */
    public static void onActivate(ManasRaceInstance instance, LivingEntity entity) {
        CompoundTag tag = instance.getTag();
        if (tag == null || !tag.contains(KEPT) || instance.getRace() instanceof LineRace || !(entity instanceof ServerPlayer player)) return;
        for (Spec.Ability a : Spec.Ability.values()) {
            if (a.kept && a.name().equals(tag.getString(KEPT))) RaceAbilities.activate(a, 2, instance, player);
        }
    }

    /** Uses an ability, unless it rests; false if it did nothing. */
    static boolean use(Spec.Ability ability, int stage, ManasRaceInstance instance, ServerPlayer player) {
        String name = ability.name().toLowerCase(Locale.ROOT);
        Optional<KeyPower> data = DATA.get(Races.id(name));
        if (data.isEmpty()) return false;
        KeyPower p = data.get().at(stage);
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        int rest = p.resting(instance.getOrCreateTag().getLong(USED_AT), now);
        if (rest > 0) {
            player.displayClientMessage(Component.translatable("message.tensura_anotherworld.ability_resting",
                    Component.translatable("race_ability.tensura_anotherworld." + name), rest), true);
            return false;
        }
        boolean used = switch (ability) {
            case SCENT -> scent(player, p);
            case SHELL -> shell(player, p);
            case LUNGE -> dash(player, p, true);
            case POUNCE -> dash(player, p, false);
            case WING_BURST -> burst(player, p);
            case RALLY -> rally(player, p);
            case PRESSURE -> pressure(player, p);
            case ROOTS -> roots(player, p);
            case HOWL -> howl(player, p);
            case SLAM -> slam(player, p);
            case LEAP -> leap(player, p);
            case DRIFT -> drift(player, p);
            default -> false;
        };
        if (!used) return false;
        instance.getOrCreateTag().putLong(USED_AT, now);
        instance.markDirty();
        RaceAPI.getRaceFrom(player).markDirty();
        return true;
    }

    // --- the abilities ----------------------------------------------------------------------------------------------

    /** Kobolds: every creature near shows through walls, and the legs to get away. */
    private static boolean scent(ServerPlayer p, KeyPower k) {
        near(p, k.range(), e -> e != p).forEach(e -> give(e, MobEffects.GLOWING, k.duration(), 0));
        give(p, MobEffects.MOVEMENT_SPEED, k.duration(), level(k));
        sound(p, SoundEvents.WOLF_PANT, 1.3F);
        return true;
    }

    /** Beetles: the shell closes - little gets through, and little moves it or it. */
    private static boolean shell(ServerPlayer p, KeyPower k) {
        give(p, MobEffects.DAMAGE_RESISTANCE, k.duration(), level(k));
        give(p, MobEffects.MOVEMENT_SLOWDOWN, k.duration(), 1);
        particles(p, ParticleTypes.CRIT, 24, 0.6);
        sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.7F);
        return true;
    }

    /** Mantis (everyone on the way) and tiger (the first, held down): a dash along the look, striking. */
    private static boolean dash(ServerPlayer p, KeyPower k, boolean through) {
        Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
        Vec3 end = p.level().clip(new ClipContext(eye, eye.add(look.scale(k.range())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        List<LivingEntity> hit = p.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.2),
                e -> prey(p, e) && e.getBoundingBox().inflate(1.2).clip(eye, end).isPresent());
        hit.sort(Comparator.comparingDouble(p::distanceToSqr));
        for (LivingEntity e : through ? hit : hit.subList(0, Math.min(1, hit.size()))) {
            strike(p, e, k.power());
            if (!through) give(e, MobEffects.MOVEMENT_SLOWDOWN, k.duration(), 3);
        }
        // in the air a body goes some eleven times its first tick's way
        double v = k.range() / 8;
        push(p, new Vec3(look.x * v, Math.max(0.3, look.y * v), look.z * v));
        particles(p, ParticleTypes.SWEEP_ATTACK, 3, 0.8);
        sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, through ? 1.4F : 0.8F);
        return true;
    }

    /** Wasps: a beat of the wings throws them up and into a glide. */
    private static boolean burst(ServerPlayer p, KeyPower k) {
        if (p.isPassenger()) return false;
        Vec3 look = p.getLookAngle();
        push(p, new Vec3(look.x * 0.6, up(k.power()), look.z * 0.6));
        p.resetFallDistance();
        // the game ends a glide without elytra the next tick: without them the wings carry it down slowly
        if (p.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(p)) p.startFallFlying();
        else give(p, MobEffects.SLOW_FALLING, k.duration(), 0);
        particles(p, ParticleTypes.CLOUD, 12, 0.4);
        sound(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 1.0F);
        return true;
    }

    /** Ants: a call mind to mind - they and their allies near fight and dig as one. */
    private static boolean rally(ServerPlayer p, KeyPower k) {
        for (LivingEntity e : near(p, k.range(), e -> e == p || Allies.isAlly(p, e))) {
            give(e, MobEffects.DAMAGE_BOOST, k.duration(), level(k));
            give(e, MobEffects.DIG_SPEED, k.duration(), level(k));
            particles(e, ParticleTypes.HAPPY_VILLAGER, 6, 0.5);
        }
        sound(p, SoundEvents.BEEHIVE_WORK, 0.6F);
        return true;
    }

    /** The Insect Lord: its presence breaks on every foe near - struck, weakened, slowed, thrown back. */
    private static boolean pressure(ServerPlayer p, KeyPower k) {
        for (LivingEntity e : near(p, k.range(), e -> foe(p, e))) {
            strike(p, e, k.power());
            give(e, MobEffects.WEAKNESS, k.duration(), 1);
            give(e, MobEffects.MOVEMENT_SLOWDOWN, k.duration(), 1);
            away(p, e, 1.2);
        }
        particles(p, ParticleTypes.SONIC_BOOM, 1, 0);
        sound(p, SoundEvents.WARDEN_ROAR, 1.3F);
        return true;
    }

    /** Dryads: roots hold every foe near and feed the dryad; twice as far among Dryas trees. */
    private static boolean roots(ServerPlayer p, KeyPower k) {
        double range = k.range() * (RaceAbilities.inGrove(p) ? 2 : 1);
        for (LivingEntity e : near(p, range, e -> foe(p, e) && e.onGround())) {
            give(e, MobEffects.MOVEMENT_SLOWDOWN, k.duration(), 9);
            e.setDeltaMovement(Vec3.ZERO);
            particles(e, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState()), 20, 0.4);
        }
        give(p, MobEffects.REGENERATION, k.duration(), level(k));
        particles(p, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState()), 40, range / 3);
        sound(p, SoundEvents.MANGROVE_ROOTS_BREAK, 0.6F);
        return true;
    }

    /** Wolves: the pack runs and bites harder, the prey shows. */
    private static boolean howl(ServerPlayer p, KeyPower k) {
        for (LivingEntity e : near(p, k.range(), e -> true)) {
            if (e == p || Allies.isAlly(p, e)) {
                give(e, MobEffects.MOVEMENT_SPEED, k.duration(), level(k));
                give(e, MobEffects.DAMAGE_BOOST, k.duration(), 0);
            } else if (foe(p, e)) {
                give(e, MobEffects.GLOWING, k.duration(), 0);
            }
        }
        sound(p, SoundEvents.WOLF_HOWL, 1.0F);
        return true;
    }

    /** Bears: the ground struck - every foe near is hurt, slowed and thrown back. */
    private static boolean slam(ServerPlayer p, KeyPower k) {
        if (!p.onGround()) return false;
        for (LivingEntity e : near(p, k.range(), e -> foe(p, e))) {
            strike(p, e, k.power());
            give(e, MobEffects.MOVEMENT_SLOWDOWN, k.duration(), 2);
            away(p, e, 1.0);
        }
        particles(p, new BlockParticleOption(ParticleTypes.BLOCK, p.getBlockStateOn()), 80, k.range() / 3);
        sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.9F);
        return true;
    }

    /** Rabbits: a great leap, landed without harm. */
    private static boolean leap(ServerPlayer p, KeyPower k) {
        if (!p.onGround()) return false;
        Vec3 look = p.getLookAngle();
        push(p, new Vec3(look.x * 0.9, up(k.power()), look.z * 0.9));
        // as a wind charge's jump: no harm from falling back to where it began
        p.currentImpulseImpactPos = p.position();
        p.setIgnoreFallDamageFromCurrentImpulse(true);
        particles(p, ParticleTypes.CLOUD, 10, 0.3);
        sound(p, SoundEvents.RABBIT_JUMP, 0.8F);
        return true;
    }

    /** Lesser elementals: the unformed body lets go of the ground - up a little, then a slow way down. */
    private static boolean drift(ServerPlayer p, KeyPower k) {
        push(p, new Vec3(p.getDeltaMovement().x, up(k.power()), p.getDeltaMovement().z));
        give(p, MobEffects.SLOW_FALLING, k.duration(), 0);
        particles(p, ParticleTypes.END_ROD, 12, 0.4);
        sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F);
        return true;
    }

    // --- shared -----------------------------------------------------------------------------------------------------

    /** The first tick's speed that carries a body {@code blocks} up (gravity 0.08, drag 0.98: near enough to 24). */
    static double up(double blocks) {
        return Math.sqrt(2 * 0.08 * blocks) * (1 + blocks / 100);
    }

    private static int level(KeyPower k) {
        return Math.max(0, (int) k.power() - 1);
    }

    /** What a blow aimed by the player may hit: anything but itself, its allies and players it may not harm. */
    private static boolean prey(ServerPlayer p, LivingEntity e) {
        if (e == p || !e.isAlive() || Allies.isAlly(p, e)) return false;
        return !(e instanceof Player other) || !other.getAbilities().invulnerable && !other.isSpectator() && p.canHarmPlayer(other);
    }

    /** What an ability all around the player takes for a foe: monsters, whatever fights it or its allies, other players. */
    private static boolean foe(ServerPlayer p, LivingEntity e) {
        if (!prey(p, e)) return false;
        if (e instanceof Player || e instanceof Enemy) return true;
        LivingEntity target = e instanceof Mob mob ? mob.getTarget() : null;
        return target != null && (target == p || Allies.isAlly(p, target));
    }

    private static List<LivingEntity> near(ServerPlayer p, double range, Predicate<LivingEntity> which) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range),
                e -> e.isAlive() && e.distanceToSqr(p) <= range * range && which.test(e));
    }

    private static void strike(ServerPlayer p, LivingEntity e, double times) {
        e.hurt(p.damageSources().playerAttack(p), (float) (p.getAttributeValue(Attributes.ATTACK_DAMAGE) * times));
    }

    private static void away(ServerPlayer p, LivingEntity e, double strength) {
        e.knockback(strength, p.getX() - e.getX(), p.getZ() - e.getZ());
    }

    private static void push(ServerPlayer p, Vec3 motion) {
        p.setDeltaMovement(motion);
        p.hasImpulse = true;
        p.hurtMarked = true;
    }

    private static void give(LivingEntity e, Holder<MobEffect> effect, double seconds, int level) {
        e.addEffect(new MobEffectInstance(effect, (int) (seconds * 20), level, false, true, true));
    }

    private static void particles(LivingEntity e, ParticleOptions particle, int count, double spread) {
        ((ServerLevel) e.level()).sendParticles(particle, e.getX(), e.getY() + e.getBbHeight() / 3, e.getZ(), count, spread, 0.3, spread, 0.05);
    }

    private static void sound(ServerPlayer p, SoundEvent sound, float pitch) {
        p.level().playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, 1.0F, pitch);
    }
}
