package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Map;

/**
 * A soul grade from {@code data/<ns>/rebirth/grade/*.json}. Reaching it takes a reincarnation once this life's
 * EP reaches {@code min_ep} and its {@code kills} are done (counted from the start of this life); it allows
 * {@code locks} skills to be carried through the next reincarnation, and adds {@code ep_bonus} (0.05 = +5 %)
 * to max magicules and aura for good. Carrying skills costs a share of the EP held (see {@link #minEp(int, double)}).
 * <pre>{@code
 * { "grade": 2, "min_ep": 200000, "kills": { "tensura:orc_lord": 1 }, "locks": 2, "ep_bonus": 0.05 }
 * }</pre>
 */
public record Grade(int grade, double minEp, Map<String, Integer> kills, int locks, double epBonus) {
    /** The most kept skills take together, so a grade can always be reached. */
    private static final double MOST_TAKEN = 0.95;

    /**
     * EP to hold with {@code locked} skills carried: each takes {@code share} (0.1 = 10 %) of the EP held, and what is
     * left must still reach {@code min_ep}.
     */
    public double minEp(int locked, double share) {
        double taken = Math.min(MOST_TAKEN, share * Math.max(0, locked));
        return taken <= 0 ? minEp : Math.ceil(minEp / (1 - taken) - 1e-6);
    }

    public static final Codec<Grade> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 100).fieldOf("grade").forGetter(Grade::grade),
            Codec.doubleRange(0, Double.MAX_VALUE).optionalFieldOf("min_ep", 0.0).forGetter(Grade::minEp),
            Codec.unboundedMap(Codec.STRING, Codec.intRange(1, 1_000_000)).optionalFieldOf("kills", Map.of()).forGetter(Grade::kills),
            Codec.intRange(0, 100).optionalFieldOf("locks", 1).forGetter(Grade::locks),
            Codec.doubleRange(0, 100).optionalFieldOf("ep_bonus", 0.0).forGetter(Grade::epBonus)
    ).apply(i, Grade::new));
}
