package nz.co.draconicartsautomata.tensura_anotherworld.skills.registry;

import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Use;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** Effects of our own, where Tensura has none that fits. */
public final class SkillsEffects {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Skills.MOD_ID);

    /**
     * Temporal stasis (Gabriel's Fixation, Snow Crystal): the creature is fixed in its current state - nothing can
     * hurt it (the damage hook cancels everything while it lasts). Paired with Tensura's imprisonment to stop it moving.
     */
    public static final DeferredHolder<MobEffect, MobEffect> STASIS = EFFECTS.register("stasis",
            () -> new SkillEffect(MobEffectCategory.NEUTRAL, 0xBFE6FF));

    /**
     * Leviathan's degradation: abilities worn down by a stronger power - 10% less attack and magicule recovery per
     * level.
     */
    public static final DeferredHolder<MobEffect, MobEffect> DEGRADED = EFFECTS.register("degraded",
            () -> new SkillEffect(MobEffectCategory.HARMFUL, 0x2A4D7A)
                    .addAttributeModifier(Attributes.ATTACK_DAMAGE, Skills.id("degraded"), -0.1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(TensuraAttributes.MAGICULE_REGENERATION_MULTIPLIER, Skills.id("degraded"), -0.1,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Sandalphon's Remove: defensive barriers broken down - none of the creature's barriers stop anything while it lasts. */
    public static final DeferredHolder<MobEffect, MobEffect> SHATTERED = EFFECTS.register("shattered",
            () -> new SkillEffect(MobEffectCategory.HARMFUL, 0x9A9AFF));

    /** Raguel's Amplification on an attack: the next blow is multiplied (x2 per level above the first: 2, 4, 8...). */
    public static final DeferredHolder<MobEffect, MobEffect> AMPLIFIED = EFFECTS.register("amplified",
            () -> new SkillEffect(MobEffectCategory.BENEFICIAL, 0xFFB000));

    /**
     * Samael's Lethal Dose: the deadly poison made for the target - Tensura's fatal poison numbers (2 x level damage a
     * second, as fatal poison damage) as an effect of our own, because Nightmare's utils strips Tensura's fatal and
     * magicule poison from every mob every other tick, which left the skill dead against creatures.
     */
    public static final DeferredHolder<MobEffect, MobEffect> LETHAL_DOSE = EFFECTS.register("lethal_dose",
            LethalDose::new);

    private SkillsEffects() {
    }

    /** Remembers whose Lethal Dose {@code target} carries. */
    public static void dosedBy(LivingEntity target, Use use) {
        LethalDose.dosedBy(target, use);
    }

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }

    /** MobEffect's constructor is protected. */
    static class SkillEffect extends MobEffect {
        SkillEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }

    /** The effect of {@link #LETHAL_DOSE}; damage is credited to the skill's user while the creature is remembered. */
    static class LethalDose extends SkillEffect {
        private static final Map<LivingEntity, Use> USES = Collections.synchronizedMap(new WeakHashMap<>());

        LethalDose() {
            super(MobEffectCategory.HARMFUL, 0x52008F);
        }

        /** Remembers whose dose {@code target} carries (kill credit, Tensura's resistances and analysis). */
        static void dosedBy(LivingEntity target, Use use) {
            USES.put(target, use);
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            if (entity.getHealth() <= 0 || !(entity.level() instanceof ServerLevel level)) return entity.getHealth() > 0;
            Use use = USES.get(entity);
            DamageSource source = use != null ? use.source(TensuraDamageTypes.FATAL_POISON) : level.damageSources().source(TensuraDamageTypes.FATAL_POISON);
            entity.hurt(source, 2.0F * (amplifier + 1));
            return true;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 20 == 0;
        }
    }
}
