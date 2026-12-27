package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.effect.template.TensuraMobEffect;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.function.Supplier;

/** Passives that are an attribute change on the owner or an effect kept on the owner or those around them. */
public final class Auras {
    private Auras() {
    }

    /** {@code amount} on {@code attribute} while on (e.g. All of Creation: ability learning gain). */
    public static Passive attribute(String id, Supplier<Holder<Attribute>> attribute, double amount, AttributeModifier.Operation op) {
        ResourceLocation key = Skills.id(id);
        return new Passive() {
            @Override
            public void start(LivingEntity owner, ManasSkillInstance instance) {
                AttributeInstance a = owner.getAttribute(attribute.get());
                if (a != null) a.addOrReplacePermanentModifier(new AttributeModifier(key, amount, op));
            }

            @Override
            public void stop(LivingEntity owner, ManasSkillInstance instance) {
                AttributeInstance a = owner.getAttribute(attribute.get());
                if (a != null) a.removeModifier(key);
            }

            @Override
            public void second(LivingEntity owner, ManasSkillInstance instance) {
                start(owner, instance);                            // back after death / reload
            }
        };
    }

    /** {@code effect} kept on the owner while on, paying {@code upkeep} a second (e.g. future prediction). */
    public static Passive self(Supplier<Holder<MobEffect>> effect, int amplifier, double upkeep) {
        return new Passive() {
            @Override
            public double upkeep() {
                return upkeep;
            }

            @Override
            public void second(LivingEntity owner, ManasSkillInstance instance) {
                TensuraMobEffect.addEffect(owner, new MobEffectInstance(effect.get(), 50, amplifier, false, false, true), owner, instance.getSkill());
            }

            @Override
            public void stop(LivingEntity owner, ManasSkillInstance instance) {
                owner.removeEffect(effect.get());
            }
        };
    }

    /**
     * {@code effect} kept on every creature within {@code radius} that isn't the owner's ally (or, {@code allies},
     * on the owner's allies) while on.
     */
    public static Passive around(Supplier<Holder<MobEffect>> effect, int amplifier, double radius, boolean allies, double upkeep) {
        return new Passive() {
            @Override
            public double upkeep() {
                return upkeep;
            }

            @Override
            public void second(LivingEntity owner, ManasSkillInstance instance) {
                for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
                    if (e == owner || Allies.isAlly(owner, e) != allies) continue;
                    TensuraMobEffect.addEffect(e, new MobEffectInstance(effect.get(), 50, amplifier, false, true, true), owner, instance.getSkill());
                }
            }
        };
    }
}
