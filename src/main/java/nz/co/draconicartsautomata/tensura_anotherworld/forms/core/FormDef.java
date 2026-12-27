package nz.co.draconicartsautomata.tensura_anotherworld.forms.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * A body from {@code data/<ns>/forms/form/*.json}: drawn as {@code entity} (absent = the normal player model) at
 * absolute size {@code scale} (1.0 = a normal player; absent = leave the size alone - Tensura's races size
 * themselves). What the body physically does comes with it: {@code abilities} (wings fly, fins swim) and
 * {@code attributes} (attribute id -> amount added). Never skills - a form doesn't grant its race's skills.
 * {@code polymorph}: polymorph scrolls and the Curse of Shapes can turn creatures into it.
 * {@code look}: sculpted parts drawn over a player's own model in this form ({@code assets/<ns>/geometry/look/<path>.json}
 * with {@code textures/entity/look/<path>.png}, written by {@code scripts/forms/looks.py}): the Demon Lord's horns and
 * wings, the Hero's halo and armour. {@code aura}: a particle type that drifts off the body while the form is held.
 * {@code hand}: for a body without arms (a slime), the colour of the soft limb it reaches out with in first person.
 * <pre>{@code { "entity": "tensura:goblin" }    { "scale": 1.0 }    { "entity": "minecraft:pig", "scale": 0.6, "polymorph": true }
 * { "scale": 1.25, "abilities": ["fly"], "attributes": { "minecraft:generic.armor": 6 },
 *   "look": "tensura_anotherworld:demon_lord", "aura": "tensura_anotherworld:demon_aura" }}</pre>
 */
public record FormDef(Optional<String> entity, Optional<Double> scale, List<Ability> abilities, Map<String, Double> attributes,
                      boolean polymorph, Optional<String> look, Optional<String> aura, Optional<Integer> hand) {
    /** What a body can physically do. */
    public enum Ability implements StringRepresentable {
        /** Wings: players fly freely, creatures count as fliers (esicore Mobility). */
        FLY,
        /** Fins and gills: swims fast and hardly needs air. */
        SWIM;

        public static final Codec<Ability> CODEC = StringRepresentable.fromEnum(Ability::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final Codec<Integer> HAND = Codec.STRING.comapFlatMap(s -> {
        try {
            return DataResult.success(Integer.parseInt(s.startsWith("#") ? s.substring(1) : s, 16) & 0xFFFFFF);
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "not a colour (#RRGGBB): " + s);
        }
    }, c -> String.format(Locale.ROOT, "#%06X", c));

    public static final Codec<FormDef> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("entity").forGetter(FormDef::entity),
            Codec.doubleRange(0.0625, 16).optionalFieldOf("scale").forGetter(FormDef::scale),
            Ability.CODEC.listOf().optionalFieldOf("abilities", List.of()).forGetter(FormDef::abilities),
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("attributes", Map.of()).forGetter(FormDef::attributes),
            Codec.BOOL.optionalFieldOf("polymorph", false).forGetter(FormDef::polymorph),
            Codec.STRING.optionalFieldOf("look").forGetter(FormDef::look),
            Codec.STRING.optionalFieldOf("aura").forGetter(FormDef::aura),
            HAND.optionalFieldOf("hand").forGetter(FormDef::hand)
    ).apply(i, FormDef::new));

    public boolean can(Ability ability) {
        return abilities.contains(ability);
    }
}
