package nz.co.draconicartsautomata.tensura_anotherworld.forms.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;

/**
 * A creature's form state: whether it chose its human form, a forced form and when that wears off
 * (game time; 0 = until cleared), the shift it holds (one of our transformations) and until when shifting rests, and
 * the form currently shown (resolved by the server), and the animal a beast is of ({@link nz.co.draconicartsautomata.tensura_anotherworld.forms.core.FormRules#KIN}).
 */
public record FormState(boolean human, Optional<String> forced, long forcedUntil, Optional<String> shift, long restUntil,
                        Optional<String> current, Optional<String> kin) {
    public static final FormState NONE = new FormState(false, Optional.empty(), 0, Optional.empty(), 0, Optional.empty(), Optional.empty());

    public static final Codec<FormState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("human", false).forGetter(FormState::human),
            Codec.STRING.optionalFieldOf("forced").forGetter(FormState::forced),
            Codec.LONG.optionalFieldOf("forced_until", 0L).forGetter(FormState::forcedUntil),
            Codec.STRING.optionalFieldOf("shift").forGetter(FormState::shift),
            Codec.LONG.optionalFieldOf("rest_until", 0L).forGetter(FormState::restUntil),
            Codec.STRING.optionalFieldOf("current").forGetter(FormState::current),
            Codec.STRING.optionalFieldOf("kin").forGetter(FormState::kin)
    ).apply(i, FormState::new));

    public FormState withHuman(boolean human) {
        return new FormState(human, forced, forcedUntil, shift, restUntil, current, kin);
    }

    public FormState withForced(Optional<String> forced, long until) {
        return new FormState(human, forced, until, shift, restUntil, current, kin);
    }

    public FormState withShift(Optional<String> shift, long restUntil) {
        return new FormState(human, forced, forcedUntil, shift, restUntil, current, kin);
    }

    public FormState withCurrent(Optional<String> current) {
        return new FormState(human, forced, forcedUntil, shift, restUntil, current, kin);
    }

    public FormState withKin(String kin) {
        return new FormState(human, forced, forcedUntil, shift, restUntil, current, Optional.of(kin));
    }
}
