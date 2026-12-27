package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * A power that works on its own while its ultimate is toggled on: barriers, auras, bodies. {@link #upkeep()} is paid
 * every second; when it can't be, the ultimate switches off.
 */
public interface Passive {
    /** Magicules a second while on. */
    default double upkeep() {
        return 0;
    }

    default void start(LivingEntity owner, ManasSkillInstance instance) {
    }

    default void stop(LivingEntity owner, ManasSkillInstance instance) {
    }

    /** Once a second while on. */
    default void second(LivingEntity owner, ManasSkillInstance instance) {
    }

    /** Whether {@link #tick} runs (every tick while on - for things that move the owner). */
    default boolean ticks() {
        return false;
    }

    default void tick(LivingEntity owner, ManasSkillInstance instance) {
    }

    /** True cancels an attack on the owner outright (before armour, before anything else sees it). */
    default boolean blocks(LivingEntity owner, ManasSkillInstance instance, DamageSource source, float amount) {
        return false;
    }

    /** The damage the owner takes, after it got through. */
    default float taken(LivingEntity owner, ManasSkillInstance instance, DamageSource source, float amount) {
        return amount;
    }

    /** True when it turns away the owner's death (having made it alive again). */
    default boolean survives(LivingEntity owner, ManasSkillInstance instance, DamageSource source) {
        return false;
    }

    /** The damage the owner deals to {@code target}. */
    default float dealt(LivingEntity owner, ManasSkillInstance instance, LivingEntity target, DamageSource source, float amount) {
        return amount;
    }
}
