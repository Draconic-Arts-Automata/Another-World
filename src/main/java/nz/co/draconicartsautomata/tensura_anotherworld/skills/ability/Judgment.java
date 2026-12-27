package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.tensura.effect.template.TensuraMobEffect;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.registry.SkillsEffects;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;

import java.util.ArrayList;
import java.util.List;

/**
 * Sandalphon, Lord of Judgment: Remove, Dispel, Necrosis, Eraser ({@link Strikes#eraser}) and Judgment, all four at
 * once.
 */
public final class Judgment {
    private Judgment() {
    }

    interface Effect {
        void on(Use use, LivingEntity target);
    }

    static Ability targeted(String id, double magicules, int cooldown, double range, Effect effect) {
        return new Strikes.Simple(id, magicules, cooldown, use -> {
            LivingEntity target = use.target(range);
            if (target == null || Strikes.untouchable(target)) {
                use.fail("tensura_anotherworld.ability.no_target");
                return false;
            }
            effect.on(use, target);
            use.level().sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY() + 1, target.getZ(), 20, 0.4, 0.8, 0.4, 0.2);
            use.cast();
            return true;
        });
    }

    /** Remove: breaks down the target's defensive barriers - Tensura's barriers gone, and none hold for {@code seconds}. */
    static void remove(Use use, LivingEntity target, int seconds) {
        AttributeInstance layers = target.getAttribute(TensuraAttributes.MULTILAYER_BARRIER);
        if (layers != null) layers.removeModifiers();
        target.removeEffect(TensuraMobEffects.getReference(TensuraMobEffects.PHYSICAL_BARRIER));
        target.removeEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_BARRIER));
        target.addEffect(new MobEffectInstance(SkillsEffects.SHATTERED, seconds * 20, 0), use.user());
    }

    /** Dispel: counteracts the magical effects on the target - every beneficial effect ends. */
    static void dispel(LivingEntity target) {
        List<Holder<MobEffect>> good = new ArrayList<>();
        for (MobEffectInstance e : target.getActiveEffects()) if (e.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL) good.add(e.getEffect());
        for (Holder<MobEffect> e : good) target.removeEffect(e);
    }

    /**
     * Necrosis: destroys the target's mana circuits for {@code seconds} - no magic (Tensura's anti-magic), no healing
     * (Tensura's curse stops it) and its magicules barely recover (energy blockade).
     */
    static void necrosis(Use use, LivingEntity target, int seconds) {
        for (var effect : List.of(TensuraMobEffects.ANTI_MAGIC, TensuraMobEffects.CURSE, TensuraMobEffects.ENERGY_BLOCKADE)) {
            TensuraMobEffect.addEffect(target, new MobEffectInstance(TensuraMobEffects.getReference(effect), seconds * 20, 0, false, true, true),
                    use.user(), use.instance().getSkill(), use.mode());
        }
    }

    public static Ability remove(double magicules, int cooldown, double range, int seconds) {
        return targeted("remove", magicules, cooldown, range, (use, t) -> remove(use, t, seconds));
    }

    public static Ability dispel(double magicules, int cooldown, double range) {
        return targeted("dispel", magicules, cooldown, range, (use, t) -> dispel(t));
    }

    public static Ability necrosis(double magicules, int cooldown, double range, int seconds) {
        return targeted("necrosis", magicules, cooldown, range, (use, t) -> necrosis(use, t, seconds));
    }

    /** Judgment: Remove, Dispel, Necrosis and Eraser at once, with devastating potency - once a day (24000 ticks). */
    public static Ability judgment(double magicules, double range, int seconds, float damage, double share) {
        return targeted("judgment", magicules, 24000, range, (use, t) -> {
            remove(use, t, seconds);
            dispel(t);
            necrosis(use, t, seconds);
            Strikes.erase(use, t, damage, share);
        });
    }
}
