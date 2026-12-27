package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Powers over a wide area that last a while: Hastur's storm, Bahamut's gravity and star, Surya's sun. */
public final class Storms {
    private Storms() {
    }

    private static List<LivingEntity> foes(LivingEntity u, Vec3 at, double radius) {
        return u.level().getEntitiesOfClass(LivingEntity.class, net.minecraft.world.phys.AABB.ofSize(at, radius * 2, radius * 2, radius * 2),
                e -> e != u && e.isAlive() && e.position().distanceTo(at) <= radius && !Allies.isAlly(u, e) && !Strikes.untouchable(e));
    }

    private static List<LivingEntity> friends(LivingEntity u, double radius) {
        return u.level().getEntitiesOfClass(LivingEntity.class, u.getBoundingBox().inflate(radius), e -> e.isAlive() && (e == u || Allies.isAlly(u, e)));
    }

    private static void move(LivingEntity e, Vec3 motion) {
        e.setDeltaMovement(motion);
        e.hurtMarked = true;
    }

    /** Moves a foe as far as it lets itself be moved (its knockback resistance: bosses mostly stand). */
    private static void sweep(LivingEntity e, Vec3 motion) {
        double gives = 1 - Mth.clamp(e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        if (gives > 0) move(e, e.getDeltaMovement().lerp(motion, gives));
    }

    /**
     * Hastur's storm: for {@code seconds} it goes where the user goes. Foes within {@code radius} are swept round, cut by the wind and
     * struck by lightning; the user and allies in it are quick, leap high and fall softly.
     */
    public static Ability starwindStorm(double magicules, int cooldown, double radius, int seconds, float wind, float bolt) {
        return new Strikes.Simple("starwind_storm", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            Ongoing.start(use, "storm", seconds * 20, age -> {
                ServerLevel level = use.level();
                List<LivingEntity> foes = age % 5 == 0 ? foes(u, u.position(), radius) : List.of();
                for (LivingEntity e : foes) {
                    Vec3 d = e.position().subtract(u.position());
                    double r = Math.max(1, d.horizontalDistance());
                    sweep(e, new Vec3(-d.z / r * 0.55, 0.12, d.x / r * 0.55).add(d.x / r * -0.08, 0, d.z / r * -0.08));
                    if (age % 20 == 0) e.hurt(use.source(TensuraDamageTypes.WIND_ELEMENTAL), wind);
                }
                if (age % 40 == 10 && !foes.isEmpty()) {
                    LivingEntity struck = foes.get(u.getRandom().nextInt(foes.size()));
                    LightningBolt flash = EntityType.LIGHTNING_BOLT.create(level);
                    if (flash != null) {
                        flash.moveTo(struck.position());
                        flash.setVisualOnly(true);
                        level.addFreshEntity(flash);
                    }
                    struck.hurt(use.source(TensuraDamageTypes.LIGHTNING), bolt);
                }
                if (age % 10 == 0) for (LivingEntity f : friends(u, radius)) {
                    f.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, false, false, true));
                    f.addEffect(new MobEffectInstance(MobEffects.JUMP, 40, 1, false, false, true));
                    f.resetFallDistance();
                }
                for (int i = 0; i < 6; i++) {
                    double a = age * 0.12 + i * Math.PI / 3, r = radius * (0.35 + 0.1 * i);
                    level.sendParticles(ParticleTypes.CLOUD, u.getX() + Math.cos(a) * r, u.getY() + 0.5 + i * 0.7, u.getZ() + Math.sin(a) * r, 1, 0.2, 0.2, 0.2, 0.02);
                }
                return true;
            });
            use.level().playSound(null, u.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), u.getSoundSource(), 1, 0.8F);
            use.cast();
            return true;
        });
    }

    /** Riding the wind: the user and allies within {@code radius} are carried off the way the user looks, and land softly. */
    public static Ability rideWind(double magicules, int cooldown, double radius, double speed) {
        return new Strikes.Simple("ride_wind", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            Vec3 way = u.getLookAngle().scale(speed);
            for (LivingEntity f : friends(u, radius)) {
                move(f, new Vec3(way.x, Math.max(0.25, way.y), way.z));
                f.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false, true));
                f.resetFallDistance();
            }
            use.level().sendParticles(ParticleTypes.GUST, u.getX(), u.getY() + 0.5, u.getZ(), 4, 1, 0.2, 1, 0);
            use.cast();
            return true;
        });
    }

    /** Where the user looks within {@code range}: the creature there, the block, or the end of the look. */
    private static Vec3 aimed(Use use, double range) {
        LivingEntity target = use.target(range), u = use.user();
        if (target != null) return target.position();
        return u.level().clip(new ClipContext(u.getEyePosition(), u.getEyePosition().add(u.getLookAngle().scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, u)).getLocation();
    }

    /** Bahamut crushes a place: for {@code seconds} everything hostile within {@code radius} of it is pressed to the ground, {@code damage} twice a second. */
    public static Ability gravityCrush(double magicules, int cooldown, double range, double radius, int seconds, float damage) {
        return new Strikes.Simple("gravity_crush", magicules, cooldown, use -> {
            Vec3 at = aimed(use, range);
            Ongoing.start(use, "crush", seconds * 20, age -> {
                for (LivingEntity e : foes(use.user(), at, radius)) {
                    Vec3 v = e.getDeltaMovement();
                    sweep(e, new Vec3(v.x * 0.3, Math.min(v.y, -1.2), v.z * 0.3));
                    if (age % 10 != 0) continue;
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, false, false, true));
                    e.hurt(use.source(TensuraDamageTypes.GRAVITY_PRESS), damage);
                }
                for (int i = 0; i < 12; i++) {
                    double a = age * 0.05 + i * Math.PI / 6;
                    use.level().sendParticles(ParticleTypes.REVERSE_PORTAL, at.x + Math.cos(a) * radius, at.y + 0.2 + (age * 3 + i * 7) % 20 * 0.1, at.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
                }
                return true;
            });
            use.level().playSound(null, BlockPos.containing(at), SoundEvents.WARDEN_SONIC_BOOM, use.user().getSoundSource(), 1, 0.5F);
            use.cast();
            return true;
        });
    }

    /**
     * Bahamut's little star: it flies a block a tick the way the user looks, pulls foes to it, and bursts at the first of them, at a wall or
     * after {@code range} blocks: {@code damage} in the middle, less to {@code radius}. The land takes no harm.
     */
    public static Ability littleStar(double magicules, int cooldown, int range, double radius, float damage) {
        return new Strikes.Simple("little_star", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            Vec3 way = u.getLookAngle().normalize();
            Vec3[] at = {u.getEyePosition().add(way)};
            ServerLevel sky = use.level();
            Ongoing.start(use, "star", range, age -> {
                if (u.level() != sky) return false;
                Vec3 next = at[0].add(way);
                boolean wall = u.level().clip(new ClipContext(at[0], next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, u)).getType() != HitResult.Type.MISS;
                if (!wall) at[0] = next;
                boolean met = false;
                for (LivingEntity e : foes(u, at[0], radius)) {
                    Vec3 d = at[0].subtract(e.position().add(0, e.getBbHeight() / 2, 0));
                    if (d.length() < 1.5 + e.getBbWidth() / 2) met = true;
                    else e.push(d.normalize().scale(0.25));
                }
                use.level().sendParticles(ParticleTypes.END_ROD, at[0].x, at[0].y, at[0].z, 12, 0.25, 0.25, 0.25, 0.01);
                use.level().sendParticles(ParticleTypes.FLAME, at[0].x, at[0].y, at[0].z, 6, 0.15, 0.15, 0.15, 0.01);
                return !wall && !met;
            }, () -> {
                if (!(u.level() instanceof ServerLevel level) || level != sky) return;         // left behind in another world
                for (LivingEntity e : foes(u, at[0], radius)) {
                    double far = e.position().distanceTo(at[0]) / radius;
                    e.hurt(use.source(TensuraDamageTypes.GRAVITY_EXPLODE), (float) (damage * (1 - 0.7 * Math.min(1, far))));
                }
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at[0].x, at[0].y, at[0].z, 1, 0, 0, 0, 0);
                level.sendParticles(ParticleTypes.END_ROD, at[0].x, at[0].y, at[0].z, 120, 1, 1, 1, 0.4);
                level.playSound(null, BlockPos.containing(at[0]), SoundEvents.GENERIC_EXPLODE.value(), u.getSoundSource(), 3, 0.6F);
            });
            use.cast();
            return true;
        });
    }

    /**
     * Surya's sun: for {@code seconds} it stands {@code height} blocks over the user. Each second it burns every foe within {@code radius} that
     * it shines on (the undead twice as hard), and heals the user and allies by {@code heal} of their health.
     */
    public static Ability sun(double magicules, int cooldown, double height, double radius, int seconds, float damage, float heal) {
        return new Strikes.Simple("sun_overhead", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            Ongoing.start(use, "sun", seconds * 20, age -> {
                Vec3 sun = u.position().add(0, height, 0);
                if (age % 20 == 0) {
                    for (LivingEntity e : foes(u, u.position(), radius)) {
                        // whether its light falls on them: the sun itself may stand in a roof, so looked for from them
                        BlockHitResult between = u.level().clip(new ClipContext(e.getEyePosition(), sun, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e));
                        if (between.getType() != HitResult.Type.MISS && between.getLocation().distanceTo(sun) > 2) continue;
                        e.igniteForSeconds(4);
                        e.hurt(use.source(TensuraDamageTypes.LIGHT_ELEMENTAL), e.getType().is(EntityTypeTags.UNDEAD) ? damage * 2 : damage);
                    }
                    for (LivingEntity f : friends(u, radius)) if (!SkillUtils.shouldCancelHealing(f)) f.heal(f.getMaxHealth() * heal);
                }
                if (age % 2 == 0) {
                    use.level().sendParticles(ParticleTypes.FLAME, sun.x, sun.y, sun.z, 14, 0.7, 0.7, 0.7, 0.01);
                    use.level().sendParticles(ParticleTypes.END_ROD, sun.x, sun.y, sun.z, 4, 0.9, 0.9, 0.9, 0.04);
                }
                return true;
            });
            use.level().playSound(null, u.blockPosition(), SoundEvents.BEACON_ACTIVATE, u.getSoundSource(), 1, 1.4F);
            use.cast();
            return true;
        });
    }
}
