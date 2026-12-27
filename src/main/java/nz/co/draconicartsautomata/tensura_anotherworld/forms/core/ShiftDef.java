package nz.co.draconicartsautomata.tensura_anotherworld.forms.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.Optional;

/**
 * A transformation of our own, from {@code data/<ns>/forms/shift/*.json}: the body becomes {@code form} for as long as
 * its {@code upkeep} (magicules a second) is paid; when it can't be, the body is forced back and the shift rests for
 * {@code cooldown} seconds (taking it off yourself rests it too). {@code requires}: an awakening it needs.
 * <pre>{@code { "form": "tensura_anotherworld:demon_lord", "upkeep": 500, "requires": "true_demon_lord", "cooldown": 120 }}</pre>
 */
public record ShiftDef(String form, double upkeep, Optional<Requirement> requires, int cooldown) {
    public enum Requirement implements StringRepresentable {
        TRUE_DEMON_LORD, TRUE_HERO;

        public static final Codec<Requirement> CODEC = StringRepresentable.fromEnum(Requirement::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<ShiftDef> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("form").forGetter(ShiftDef::form),
            Codec.doubleRange(0, Double.MAX_VALUE).optionalFieldOf("upkeep", 0.0).forGetter(ShiftDef::upkeep),
            Requirement.CODEC.optionalFieldOf("requires").forGetter(ShiftDef::requires),
            Codec.intRange(0, 86400).optionalFieldOf("cooldown", 60).forGetter(ShiftDef::cooldown)
    ).apply(i, ShiftDef::new));

    /** Whether a creature with these awakenings may take this shift at all (it's offered to them). */
    public boolean allowed(boolean demonLord, boolean hero) {
        return requires.map(r -> r == Requirement.TRUE_DEMON_LORD ? demonLord : hero).orElse(true);
    }

    /**
     * Why the shift can't start now (a {@code message.forms.shift.*} key), or empty if it can: resting, transformed by
     * something else, or short of a second's upkeep.
     */
    public Optional<String> blocked(boolean demonLord, boolean hero, double magicules, long now, long restUntil, boolean transformed) {
        if (!allowed(demonLord, hero)) return Optional.of("message.tensura_anotherworld.shift.not_awakened");
        if (now < restUntil) return Optional.of("message.tensura_anotherworld.shift.resting");
        if (transformed) return Optional.of("message.tensura_anotherworld.shift.transformed");
        if (magicules < upkeep) return Optional.of("message.tensura_anotherworld.shift.no_magicules");
        return Optional.empty();
    }
}
