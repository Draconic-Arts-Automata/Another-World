package nz.co.draconicartsautomata.tensura_anotherworld.nation.core;

/** What a member of another nation gives and gets in a day: goods brought to it, and their share of its trade goods. */
public final class Dues {
    private Dues() {
    }

    /** A member's day at their nation: which day, how often they brought goods, whether they took their share. */
    public record Day(long day, int gave, boolean shared) {
        /** The same day still, or a new one with nothing done yet. */
        public Day on(long today) {
            return day == today ? this : new Day(today, 0, false);
        }

        public Day gives() {
            return new Day(day, gave + 1, shared);
        }

        public Day takesShare() {
            return new Day(day, gave, true);
        }
    }

    /** The share of a bundle of {@code count} at a rank: none for a newcomer (0), then half a bundle more with each rank. */
    public static int share(int rank, int count) {
        return rank <= 0 ? 0 : (int) Math.ceil(count * rank / 2.0);
    }

    /** EP as the whole thousands ranks ask for (the framework's ranks take small whole numbers). */
    public static int thousands(double ep) {
        return (int) Math.max(0, Math.min(10_000, Math.floor(ep / 1000)));
    }
}
