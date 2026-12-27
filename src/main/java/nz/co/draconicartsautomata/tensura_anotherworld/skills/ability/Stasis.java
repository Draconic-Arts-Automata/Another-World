package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.tensura.effect.template.TensuraMobEffect;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.registry.SkillsEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Stopping things: time, states, souls. Movement is stopped with Tensura's own infinite imprisonment (no moving,
 * attacking, regenerating or flying - it also drains magicules); stasis ({@link SkillsEffects#STASIS}) makes a
 * creature untouchable.
 */
public final class Stasis {
    private Stasis() {
    }

    static void imprison(Use use, LivingEntity e, int ticks) {
        TensuraMobEffect.addEffect(e, new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.INFINITE_IMPRISONMENT), ticks, 0, false, true, true),
                use.user(), use.instance().getSkill(), use.mode());
    }

    static void stopProjectiles(Use use, double radius) {
        for (Projectile p : use.level().getEntitiesOfClass(Projectile.class, use.user().getBoundingBox().inflate(radius))) {
            p.setDeltaMovement(Vec3.ZERO);
            p.hurtMarked = true;
        }
    }

    /**
     * Time Stop: the flow of time stops within {@code radius} for {@code seconds} - everything else stands frozen and
     * projectiles hang in the air; only the user moves. Those holding an ultimate skill can still "move" in stopped
     * time (as in the story) and aren't caught.
     */
    public static Ability timeStop(double magicules, int cooldown, double radius, int seconds) {
        return new Strikes.Simple("time_stop", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            for (LivingEntity e : u.level().getEntitiesOfClass(LivingEntity.class, u.getBoundingBox().inflate(radius))) {
                if (e != u && !Strikes.hasUltimate(e) && !Strikes.untouchable(e)) imprison(use, e, seconds * 20);
            }
            stopProjectiles(use, radius);
            use.level().sendParticles(ParticleTypes.REVERSE_PORTAL, u.getX(), u.getY() + 1, u.getZ(), 150, radius / 2, 2, radius / 2, 0);
            use.cast();
            return true;
        });
    }

    /**
     * Gabriel's Snow Crystal: a world-type domain of {@code radius} - everything in it comes to an absolute halt and
     * every attack in it is nullified (the user is untouchable while it holds).
     */
    public static Ability snowCrystal(double magicules, int cooldown, double radius, int seconds) {
        return new Strikes.Simple("snow_crystal", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            for (LivingEntity e : u.level().getEntitiesOfClass(LivingEntity.class, u.getBoundingBox().inflate(radius))) {
                if (e != u && !Strikes.untouchable(e)) imprison(use, e, seconds * 20);
            }
            stopProjectiles(use, radius);
            u.addEffect(new MobEffectInstance(SkillsEffects.STASIS, seconds * 20, 0, false, true, true));
            use.level().sendParticles(ParticleTypes.SNOWFLAKE, u.getX(), u.getY() + 1, u.getZ(), 300, radius / 2, 3, radius / 2, 0.01);
            use.cast();
            return true;
        });
    }

    /**
     * Fixation: fixes a creature in its current state - temporal stasis, unable to move and unable to be harmed - for
     * {@code seconds}. The creature looked at within {@code range}; sneaking (or nobody in sight) fixes the user.
     */
    public static Ability fixation(double magicules, int cooldown, double range, int seconds) {
        return new Strikes.Simple("fixation", magicules, cooldown, use -> {
            LivingEntity target = use.user().isShiftKeyDown() ? null : use.target(range);
            if (target == null) target = use.user();
            else if (Strikes.untouchable(target)) return false;
            if (target != use.user()) imprison(use, target, seconds * 20);
            target.addEffect(new MobEffectInstance(SkillsEffects.STASIS, seconds * 20, 0, false, true, true));
            use.level().sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + 1, target.getZ(), 40, 0.4, 0.8, 0.4, 0);
            use.cast();
            return true;
        });
    }

    /**
     * Angra Mainyu's Eternal Twilight: every non-ally within {@code radius} is confined where there is no escape, its
     * soul worn down (imprisoned and soul-drained for {@code seconds}); the anguish feeds the user - {@code share} of
     * their max magicules back for each soul caught.
     */
    public static Ability eternalTwilight(double magicules, int cooldown, double radius, int seconds, double share) {
        return new Strikes.Simple("eternal_twilight", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            List<LivingEntity> caught = u.level().getEntitiesOfClass(LivingEntity.class, u.getBoundingBox().inflate(radius),
                    e -> e != u && !Allies.isAlly(u, e) && !Strikes.untouchable(e));
            for (LivingEntity e : caught) {
                imprison(use, e, seconds * 20);
                TensuraMobEffect.addEffect(e, new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.SOUL_DRAIN), seconds * 20, 1, false, true, true),
                        u, use.instance().getSkill(), use.mode());
            }
            if (!caught.isEmpty()) EnergyHelper.gainMagicule(u, EnergyHelper.getMaxMagicule(u) * share * caught.size(), EnergyHelper.GainType.NORMAL);
            use.level().sendParticles(ParticleTypes.SCULK_SOUL, u.getX(), u.getY() + 1, u.getZ(), 120, radius / 2, 2, radius / 2, 0.02);
            use.cast();
            return true;
        });
    }
}
