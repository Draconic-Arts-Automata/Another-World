package nz.co.draconicartsautomata.tensura_anotherworld.forms.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Optional;

/** The data that maps a creature's state to a form. */
public final class FormRules {
    /** The animals a beast can be: a lycanthrope is one, any other beastfolk chooses once. */
    public static final List<String> KIN = List.of("wolf", "tiger", "bear", "rabbit");
    /** In a form's id: the creature's animal. */
    public static final String KIN_SLOT = "{kin}";

    private FormRules() {
    }

    /** The race's rule, if it has one. */
    public static Optional<RaceForm> of(Optional<String> race, List<RaceForm> races) {
        return race.flatMap(id -> races.stream().filter(r -> r.races().contains(id)).findFirst());
    }

    /** Whether the creature's body depends on an animal it hasn't chosen: its race's, or its transformation's. */
    public static boolean choosesKin(Optional<String> kin, Optional<String> race, List<String> effects, List<RaceForm> races, List<TransformForm> transforms) {
        return kin.isEmpty() && (of(race, races).filter(r -> r.form().contains(KIN_SLOT)).isPresent()
                || transforms.stream().anyMatch(t -> t.form().contains(KIN_SLOT) && effects.contains(t.effect())));
    }

    /**
     * {@code data/<ns>/forms/race/*.json}: the races (Tensura race ids) whose body is {@code form}, and the
     * {@code human_form} they can switch to (absent = no human form). {@code kin}: becoming one of them makes the creature
     * of that animal kind ({@link #KIN}) for good.
     */
    public record RaceForm(List<String> races, String form, Optional<String> humanForm, Optional<String> kin) {
        public static final Codec<RaceForm> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().fieldOf("races").forGetter(RaceForm::races),
                Codec.STRING.fieldOf("form").forGetter(RaceForm::form),
                Codec.STRING.optionalFieldOf("human_form").forGetter(RaceForm::humanForm),
                Codec.STRING.optionalFieldOf("kin").forGetter(RaceForm::kin)
        ).apply(i, RaceForm::new));
    }

    /**
     * {@code data/<ns>/forms/transformation/*.json}: while {@code effect} is active the body is {@code form}; for a creature
     * of no kind yet, a form by kind is the first one's.
     */
    public record TransformForm(String effect, String form) {
        public static final Codec<TransformForm> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("effect").forGetter(TransformForm::effect),
                Codec.STRING.fieldOf("form").forGetter(TransformForm::form)
        ).apply(i, TransformForm::new));
    }

    /**
     * Which form a creature has, in priority order: a forced shape (curses, polymorph) beats a Tensura transformation,
     * which beats a shift of ours, which beats the human form a monster race switched to, which beats the race's own body.
     *
     * @param forced     forced form id, or empty
     * @param effects    ids of the creature's active effects
     * @param shift      form of the shift the creature holds, or empty
     * @param race       the creature's race id, or empty
     * @param human      whether the creature chose its human form
     * @param kin        the animal the creature is of, or empty
     * @return the form id, or empty for the normal body
     */
    public static Optional<String> resolve(Optional<String> forced, List<String> effects, Optional<String> shift,
                                           Optional<String> race, boolean human, Optional<String> kin, List<RaceForm> races, List<TransformForm> transforms) {
        if (forced.isPresent()) return forced;
        for (TransformForm t : transforms) {
            if (effects.contains(t.effect())) return Optional.of(t.form().replace(KIN_SLOT, kin.orElse(KIN.get(0))));
        }
        if (shift.isPresent()) return shift;
        return of(race, races).flatMap(r -> human && r.humanForm().isPresent() ? r.humanForm()
                : r.form().contains(KIN_SLOT) ? kin.map(k -> r.form().replace(KIN_SLOT, k)) : Optional.of(r.form()));
    }
}
