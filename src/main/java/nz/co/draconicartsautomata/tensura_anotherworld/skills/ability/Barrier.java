package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.registry.sound.TensuraSoundEvents;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.registry.SkillsEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.EnumSet;
import java.util.Set;

/**
 * A barrier that stops attacks outright, paying magicules for each one it stops (by the damage). What gets through
 * is the story's own list for each barrier:
 * <ul>
 * <li>{@link #multidimensional()} - Multidimensional Barrier: "foolproof against physical, elemental and emission-type
 * attacks", above Absolute Guard; attacks on the mind or spirit pass.</li>
 * <li>{@link #absoluteGuard()} - Absolute Guard / Universal Barrier: perfect defence, automatic; penetrated by attacks
 * imbued with ultimate skills and by spiritron (holy) attacks.</li>
 * <li>{@link #distortionField()} - Distortion Field: foolproof against physical, elemental and emission attacks; not
 * against the mind or spirit, and spiritrons slip through.</li>
 * </ul>
 * Never stops what isn't an attack (falling, drowning, hunger) nor what bypasses invulnerability.
 */
public record Barrier(Set<Pass> passes, double magiculesPerDamage) implements Passive {
    /** What a barrier lets through. */
    public enum Pass { ULTIMATE, HOLY, MIND }

    public static Barrier multidimensional() {
        return new Barrier(EnumSet.of(Pass.MIND), 8);
    }

    public static Barrier absoluteGuard() {
        return new Barrier(EnumSet.of(Pass.ULTIMATE, Pass.HOLY), 6);
    }

    public static Barrier distortionField() {
        return new Barrier(EnumSet.of(Pass.MIND, Pass.HOLY), 6);
    }

    /** Whether a field is giving something back just now (what it gives back isn't given back again). */
    private static boolean returning;

    /** Metis, Lord of Retribution: a Distortion Field that gives whoever struck it {@code share} of what it stopped. */
    public static Passive returningField(float share) {
        Barrier field = distortionField();
        return new Passive() {
            @Override
            public boolean blocks(LivingEntity owner, ManasSkillInstance instance, DamageSource source, float amount) {
                if (!field.blocks(owner, instance, source, amount)) return false;
                if (returning || !(source.getEntity() instanceof LivingEntity striker) || striker == owner || Strikes.untouchable(striker)) return true;
                returning = true;
                try {
                    striker.hurt(((TensuraSkill) instance.getSkill()).createSource(instance, owner, TensuraDamageTypes.REFLECTED, 0), Math.min(amount, 1000) * share);
                } finally {
                    returning = false;
                }
                return true;
            }
        };
    }

    @Override
    public boolean blocks(LivingEntity owner, ManasSkillInstance instance, DamageSource source, float amount) {
        if (amount <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !isAttack(source)) return false;
        if (owner.hasEffect(SkillsEffects.SHATTERED)) return false;                // Sandalphon's Remove
        TensuraDamageSource t = (TensuraDamageSource) (Object) source;
        if (t.tensura$getBarrierBypassLevel() >= Combat.BREAK_LEVEL) return false;     // a barrier-breaking blow (Abaddon)
        if (passes.contains(Pass.ULTIMATE) && t.tensura$getSkillType() == Skill.SkillType.ULTIMATE) return false;
        if (passes.contains(Pass.HOLY) && isHoly(source)) return false;
        if (passes.contains(Pass.MIND) && (t.tensura$isSpiritual() || isMind(source))) return false;
        if (EnergyHelper.isOutOfEnergy(owner, 0.0, amount * magiculesPerDamage)) return false;
        if (owner.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, owner.getX(), owner.getY() + owner.getBbHeight() / 2, owner.getZ(), 8,
                    owner.getBbWidth(), owner.getBbHeight() / 2, owner.getBbWidth(), 0.1);
            level.playSound(null, owner.blockPosition(), TensuraSoundEvents.DEFENCE_ACTIVATE.get(), TensuraSkill.ABILITY_SOUND, 0.6F, 1.4F);
        }
        return true;
    }

    /** Something hit it: a creature, a projectile, an explosion, magic or an element - not the world. */
    static boolean isAttack(DamageSource source) {
        if (source.getEntity() != null || source.getDirectEntity() != null) return true;
        if (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_LIGHTNING)) return true;
        TensuraDamageSource t = (TensuraDamageSource) (Object) source;
        return t.tensura$getAbilityInstance() != null || t.tensura$getElement() != null;
    }

    static boolean isHoly(DamageSource source) {
        return source.is(TensuraDamageTypes.HOLY_DAMAGE) || source.is(TensuraDamageTypes.LIGHT_ELEMENTAL);
    }

    static boolean isMind(DamageSource source) {
        return source.is(TensuraDamageTypes.MIND_CRUSH) || source.is(TensuraDamageTypes.MIND_REQUIEM) || source.is(TensuraDamageTypes.INSANITY)
                || source.is(TensuraDamageTypes.FEAR) || source.is(TensuraDamageTypes.SOUL_SCATTER) || source.is(TensuraDamageTypes.SOUL_CONSUMED);
    }
}
