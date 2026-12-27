package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.data.TensuraSkillTags;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.SubordinateHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.registry.SkillsEffects;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Abilities that strike: beams, dashes, executions, devouring. */
public final class Strikes {
    /** Tensura's spiritual life-forms (spirits, elementals, daemons...). */
    static final TagKey<EntityType<?>> SPIRITUAL = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("tensura", "spiritual"));

    private Strikes() {
    }

    /** A simple ability from parts. */
    record Simple(String id, double magicules, int cooldown, java.util.function.Predicate<Use> action) implements Ability {
        @Override
        public boolean use(Use use) {
            return action.test(use);
        }
    }

    /** Whether the creature holds any ultimate skill. */
    static boolean hasUltimate(LivingEntity e) {
        for (ManasSkillInstance i : SkillAPI.getSkillsFrom(e).getLearnedSkills()) if (i.is(TensuraSkillTags.ULTIMATE_SKILLS)) return true;
        return false;
    }

    static boolean untouchable(LivingEntity e) {
        return e instanceof Player p && p.getAbilities().invulnerable;
    }

    static void line(Use use, Vec3 to, ParticleOptions particle) {
        Vec3 from = use.user().getEyePosition();
        Vec3 step = to.subtract(from).normalize().scale(0.5);
        Vec3 p = from;
        for (int i = 0; i < from.distanceTo(to) * 2 && i < 200; i++, p = p.add(step)) {
            use.level().sendParticles(particle, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    /** A straight-line energy beam: {@code damage} to the first creature along the look. */
    public static Ability beam(String id, double magicules, int cooldown, double range, float damage,
                               ResourceKey<DamageType> type, ParticleOptions particle) {
        return new Simple(id, magicules, cooldown, use -> {
            LivingEntity target = use.target(range);
            line(use, target != null ? target.position().add(0, target.getBbHeight() / 2, 0)
                    : use.user().getEyePosition().add(use.user().getLookAngle().scale(range)), particle);
            use.cast();
            if (target == null || untouchable(target)) return true;          // fired into nothing: still spent
            target.hurt(use.source(type), damage);
            return true;
        });
    }

    /**
     * Cardinal Acceleration's second method: the user launches themself at sub-light speed - a "meteor bullet" along
     * the look up to {@code range} blocks (stopping at a wall), hitting everything on the way with mass and energy.
     */
    public static Ability meteor(double magicules, int cooldown, double range, float damage) {
        return new Simple("cardinal_acceleration.meteor", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            Vec3 from = u.position(), dir = u.getLookAngle().normalize();
            Vec3 wall = u.level().clip(new ClipContext(u.getEyePosition(), u.getEyePosition().add(dir.scale(range)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, u)).getLocation();
            double dist = Math.max(0, u.getEyePosition().distanceTo(wall) - 1.0);
            Vec3 to = from.add(dir.scale(dist));
            for (LivingEntity e : u.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.5))) {
                if (e == u || Allies.isAlly(u, e) || untouchable(e)) continue;
                e.hurt(use.source(TensuraDamageTypes.MAGIC_GENERIC), damage);
                e.push(dir.x * 2, 0.5, dir.z * 2);
            }
            line(use, to.add(0, 1, 0), ParticleTypes.FLAME);
            u.teleportTo(to.x, to.y, to.z);
            u.resetFallDistance();
            use.cast();
            return true;
        });
    }

    /**
     * Unconditional death (Samael's Death; Azi Dahaka's Infinite Eater on the weaker): the target dies whatever its
     * defences, by {@code type}. Players in creative are left alone.
     */
    static void kill(Use use, LivingEntity target, ResourceKey<DamageType> type) {
        DamageSource source = use.source(type);
        target.hurt(source, Float.MAX_VALUE);
        if (target.isAlive()) {
            target.setHealth(0);
            target.die(source);
        }
    }

    /**
     * Samael's Death: unconditionally kills any target within {@code range} in sight - except a spiritual life-form at
     * the ultimate level (spiritual and holding an ultimate).
     */
    public static Ability death(double magicules, int cooldown, double range) {
        return new Simple("death", magicules, cooldown, use -> {
            LivingEntity target = use.target(range);
            if (target == null || untouchable(target)) {
                use.fail("tensura_anotherworld.ability.no_target");
                return false;
            }
            if (target.getType().is(SPIRITUAL) && hasUltimate(target)) {
                use.fail("tensura_anotherworld.death.resisted", target.getDisplayName());
                return true;
            }
            kill(use, target, TensuraDamageTypes.FATAL_POISON);
            use.cast();
            return true;
        });
    }

    /**
     * Samael's Weakness Analysis and Lethal Dose: finds what kills the target and makes the deadly poison to match -
     * Tensura's fatal poison at full strength, given straight (resistance doesn't choose).
     */
    public static Ability lethalDose(double magicules, int cooldown, double range, int seconds) {
        return new Simple("lethal_dose", magicules, cooldown, use -> {
            LivingEntity target = use.target(range);
            if (target == null || untouchable(target)) {
                use.fail("tensura_anotherworld.ability.no_target");
                return false;
            }
            // forced: past resistance skills and the undead's immunity - the poison is made for this target. Our own effect, not
            // Tensura's fatal poison: Nightmare's utils strips that from every mob within two ticks
            target.forceAddEffect(new MobEffectInstance(SkillsEffects.LETHAL_DOSE, seconds * 20, 4), use.user());
            SkillsEffects.dosedBy(target, use);
            use.cast();
            return true;
        });
    }

    /**
     * Azi Dahaka's Infinite Eater and Power Absorption: a target with a lower existence value (max EP) than the user is
     * eaten with almost no resistance, and {@code share} of its EP becomes the user's.
     */
    public static Ability infiniteEater(double magicules, int cooldown, double range, double share) {
        return new Simple("infinite_eater", magicules, cooldown, use -> {
            LivingEntity target = use.target(range);
            if (target == null || untouchable(target)) {
                use.fail("tensura_anotherworld.ability.no_target");
                return false;
            }
            double theirs = EnergyHelper.getMaxEP(target);
            if (theirs >= EnergyHelper.getMaxEP(use.user())) {
                use.fail("tensura_anotherworld.eater.too_strong", target.getDisplayName());
                return true;
            }
            kill(use, target, TensuraDamageTypes.INFINITE_EATER);
            EnergyHelper.increaseMaxEP(use.user(), theirs * share / 2);           // shared by aura and magicules
            use.level().sendParticles(ParticleTypes.SQUID_INK, target.getX(), target.getY() + 1, target.getZ(), 40, 0.5, 0.8, 0.5, 0.05);
            use.cast();
            return true;
        });
    }

    /**
     * Beelzebuth devours everything in front: foes in a cone of {@code range} lose {@code damage} and {@code share} of their magicules and
     * aura to the user, and their barriers for ten seconds; attacks in flight there are eaten. A quarter of the magicules feeds followers near.
     */
    public static Ability devour(double magicules, int cooldown, double range, float damage, double share) {
        return new Simple("devour", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            Vec3 eye = u.getEyePosition(), look = u.getLookAngle();
            java.util.function.Predicate<net.minecraft.world.entity.Entity> ahead = e -> {
                Vec3 d = e.getBoundingBox().getCenter().subtract(eye);
                return d.length() <= range && d.normalize().dot(look) > 0.7 && u.hasLineOfSight(e);
            };
            double eaten = 0;
            for (LivingEntity e : u.level().getEntitiesOfClass(LivingEntity.class, u.getBoundingBox().inflate(range), ahead)) {
                if (e == u || Allies.isAlly(u, e) || untouchable(e)) continue;
                eaten += EnergyHelper.getMaxMagicule(e) * share;
                e.addEffect(new MobEffectInstance(SkillsEffects.SHATTERED, 200, 0, false, true, true), u);
                EnergyHelper.drainEnergy(e, u, share, true, EnergyHelper.DrainType.MAGICULE, EnergyHelper.GainType.NORMAL);
                EnergyHelper.drainEnergy(e, u, share, true, EnergyHelper.DrainType.AURA, EnergyHelper.GainType.NORMAL);
                e.hurt(use.source(TensuraDamageTypes.DEVOURED), damage);
            }
            for (Projectile p : u.level().getEntitiesOfClass(Projectile.class, u.getBoundingBox().inflate(range), ahead)) {
                if (p.getOwner() == u || p.getOwner() instanceof LivingEntity from && Allies.isAlly(u, from)) continue;
                if (p instanceof AbstractArrow a && a.pickup == AbstractArrow.Pickup.ALLOWED) a.spawnAtLocation(a.getPickupItemStackOrigin().copy());
                p.discard();                                                     // (somebody's trident isn't: it falls)
                eaten += 100;
                EnergyHelper.gainMagicule(u, 100, EnergyHelper.GainType.NORMAL);
            }
            List<LivingEntity> fed = u.level().getEntitiesOfClass(LivingEntity.class, u.getBoundingBox().inflate(32), e -> e != u && e.isAlive() && SubordinateHelper.isSubordinate(u, e));
            for (LivingEntity e : fed) {
                EnergyHelper.gainMagicule(e, eaten / 4 / fed.size(), EnergyHelper.GainType.NORMAL);
                if (eaten > 0) e.heal(e.getMaxHealth() * 0.1F);
            }
            for (int i = 1; i <= range; i++) {
                Vec3 at = eye.add(look.scale(i));
                use.level().sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 4 + i * 2, i * 0.25, i * 0.25, i * 0.25, 0.01);
            }
            use.cast();
            return true;
        });
    }

    /**
     * Belial's Nihilistic End: the nihility is let loose - everything alive within {@code radius} that isn't the user's
     * ally loses {@code share} of its health at once and keeps disintegrating, faster than it can regenerate.
     */
    public static Ability nihilisticEnd(double magicules, int cooldown, double radius, float share, int seconds) {
        return new Simple("nihilistic_end", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            List<LivingEntity> caught = u.level().getEntitiesOfClass(LivingEntity.class, u.getBoundingBox().inflate(radius),
                    e -> e != u && !Allies.isAlly(u, e) && !untouchable(e));
            for (LivingEntity e : caught) {
                e.hurt(use.source(TensuraDamageTypes.DISINTEGRATION), e.getMaxHealth() * share);
                e.addEffect(new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.DISINTEGRATING), seconds * 20, 1), u);
            }
            use.level().sendParticles(ParticleTypes.END_ROD, u.getX(), u.getY() + 1, u.getZ(), 200, radius / 2, 2, radius / 2, 0.05);
            use.cast();
            return true;
        });
    }

    /**
     * Sandalphon's Eraser: a precise, dense strike that identifies the target's essence and drains its energy -
     * {@code damage}, and {@code share} of its magicules and aura go to the user.
     */
    public static Ability eraser(double magicules, int cooldown, double range, float damage, double share) {
        return new Simple("eraser", magicules, cooldown, use -> {
            LivingEntity target = use.target(range);
            if (target == null || untouchable(target)) {
                use.fail("tensura_anotherworld.ability.no_target");
                return false;
            }
            erase(use, target, damage, share);
            use.cast();
            return true;
        });
    }

    static void erase(Use use, LivingEntity target, float damage, double share) {
        target.hurt(use.source(TensuraDamageTypes.MAGIC_GENERIC), damage);
        EnergyHelper.drainEnergy(target, use.user(), share, true, EnergyHelper.DrainType.MAGICULE, EnergyHelper.GainType.NORMAL);
        EnergyHelper.drainEnergy(target, use.user(), share, true, EnergyHelper.DrainType.AURA, EnergyHelper.GainType.NORMAL);
    }
}
