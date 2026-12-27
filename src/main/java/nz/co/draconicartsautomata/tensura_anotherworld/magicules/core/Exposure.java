package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

/** What dense magicules do to a living thing over time: monsters grow on them, a human body has its limits. */
public final class Exposure {
    /** However dense a place is, a monster grows at most this many times as fast as at the least density. */
    public static final double FASTEST = 4;

    private Exposure() {
    }

    /** A monster's exposure after {@code seconds} more at {@code density}: seconds as they would count at {@code least}. */
    public static double grown(double exposure, double density, double least, double seconds) {
        return density < least ? exposure : exposure + seconds * Math.min(FASTEST, density / Math.max(1, least));
    }

    /** The rank such exposure has earned: 0 common, 1 elite, 2 champion. */
    public static int rank(double exposure, double elite, double champion) {
        return exposure >= champion ? 2 : exposure >= elite ? 1 : 0;
    }

    /** Whether a density is more than a human can bear: a fixed amount, and their own EP on top. */
    public static boolean tooDense(double density, double limit, double ep) {
        return density > limit + ep;
    }

    /** Seconds of bad air behind a human, one second on: they build up to {@code grace}, and leave twice as fast. */
    public static int bad(int seconds, boolean tooDense, int grace) {
        return tooDense ? Math.min(grace, seconds + 1) : Math.max(0, seconds - 2);
    }
}
