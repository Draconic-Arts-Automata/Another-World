package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** Giving a skill to a subordinate, as numbers: what it costs, how much of the giver is out on loan, and what stands in its way. */
public final class GiftRules {
    /** What kind of skill it is, for what a follower must be to bear it. */
    public enum Kind {
        /** Common skills and resistances. */
        COMMON, EXTRA, UNIQUE
    }

    /** Why it can't be given; {@code id} names the message. */
    public enum Refusal {
        UNNAMED, HUNGRY, HAS_IT, FULL, NEEDS_GIVER, TOO_WEAK, SPENT, TOO_DEAR;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private GiftRules() {
    }

    /** The magicules a gift costs: {@code times} the skill's dearest use, at least {@code least}. */
    public static double cost(double use, double times, double least) {
        return Math.max(least, use * times);
    }

    /** The gifts still weighing on the giver at {@code now}, of the times each ends. */
    public static List<Long> weighing(List<Long> ends, long now) {
        return ends.stream().filter(end -> end > now).toList();
    }

    /** What is left of the giver's maximum, 0..1, with {@code gifts} weighing on it at {@code share} each (never under a tenth). */
    public static double left(int gifts, double share) {
        return Math.max(0.1, 1 - gifts * share);
    }

    /**
     * What stands in the way, or null: {@code given} gifts of at most {@code most}; {@code ep} of the {@code needed}; {@code weighing}
     * gifts on the giver of at most {@code bearable}; its {@code magicules} against the {@code cost}.
     */
    public static @Nullable Refusal refusal(boolean named, boolean hungry, boolean has, int given, int most, Kind kind, boolean giver,
                                                                       double ep, double needed, int weighing, int bearable, double magicules, double cost) {
        if (!named) return Refusal.UNNAMED;
        if (hungry) return Refusal.HUNGRY;
        if (has) return Refusal.HAS_IT;
        if (given >= most) return Refusal.FULL;
        if (kind == Kind.UNIQUE && !giver) return Refusal.NEEDS_GIVER;
        if (ep < needed) return Refusal.TOO_WEAK;
        if (weighing >= bearable) return Refusal.SPENT;
        return magicules < cost ? Refusal.TOO_DEAR : null;
    }
}
