package nz.co.draconicartsautomata.tensura_anotherworld.forms.world;

import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.FormDef;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a form's body physically does: its abilities (wings, fins) and attribute changes, as transient modifiers that
 * follow the form - put on when the form is taken, taken off when it ends, put back after a reload. Idempotent, so
 * the ticker calls it every time it looks at a creature.
 */
public final class Body {
    /** Air lasts about this many times as long with gills (vanilla's oxygen bonus: one air in n+1 is lost). */
    private static final double GILLS = 20;

    private Body() {
    }

    public static void apply(LivingEntity e, Optional<FormDef> def) {
        Map<ResourceLocation, Double> wanted = new HashMap<>();
        def.ifPresent(d -> {
            d.attributes().forEach((id, amount) -> {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (rl != null) wanted.merge(rl, amount, Double::sum);
            });
            if (d.can(FormDef.Ability.FLY) && e instanceof Player) wanted.merge(key(NeoForgeMod.CREATIVE_FLIGHT), 1.0, Double::sum);
            if (d.can(FormDef.Ability.SWIM)) {
                wanted.merge(key(NeoForgeMod.SWIM_SPEED), 1.0, Double::sum);
                wanted.merge(key(Attributes.OXYGEN_BONUS), GILLS, Double::sum);
            }
        });
        for (ResourceLocation attribute : touched()) {
            Optional<Holder.Reference<Attribute>> holder = BuiltInRegistries.ATTRIBUTE.getHolder(attribute);
            AttributeInstance instance = holder.map(e::getAttribute).orElse(null);
            if (instance == null) continue;
            ResourceLocation id = modifierId(attribute);
            AttributeModifier have = instance.getModifier(id);
            Double amount = wanted.get(attribute);
            if (have != null && (amount == null || have.amount() != amount)) instance.removeModifier(id);
            if (amount != null && (have == null || have.amount() != amount)) {
                instance.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
            }
        }
        // wings gone mid-air: the player falls
        if (e instanceof Player player && player.getAbilities().flying && !player.mayFly()) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
    }

    /** Every attribute any form changes (so one a reload dropped from the data still comes off). */
    private static Set<ResourceLocation> touched() {
        Set<ResourceLocation> out = new HashSet<>();
        out.add(key(NeoForgeMod.CREATIVE_FLIGHT));
        out.add(key(NeoForgeMod.SWIM_SPEED));
        out.add(key(Attributes.OXYGEN_BONUS));
        for (FormDef d : Forms.FORMS.all().values()) {
            for (String id : d.attributes().keySet()) {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (rl != null) out.add(rl);
            }
        }
        return out;
    }

    private static ResourceLocation key(Holder<Attribute> attribute) {
        return attribute.unwrapKey().orElseThrow().location();
    }

    private static ResourceLocation modifierId(ResourceLocation attribute) {
        return Forms.id("form/" + attribute.getNamespace() + "/" + attribute.getPath());
    }
}
