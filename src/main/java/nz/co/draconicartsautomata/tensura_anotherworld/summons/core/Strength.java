package nz.co.draconicartsautomata.tensura_anotherworld.summons.core;

/** How strong a caller, the called and what they fight are. EP throughout. The limits of the tiers are Tensura's own. */
public final class Strength {
    /** Tensura's SummonDaemon: below 10,000 a lesser daemon, below 140,000 a greater one, else an arch daemon. */
    public static final double GREATER = 10_000;
    public static final double ARCH = 140_000;

    private Strength() {
    }

    /** 0 lesser, 1 greater, 2 arch. */
    public static int tier(double ep) {
        return ep < GREATER ? 0 : ep < ARCH ? 1 : 2;
    }

    /** Tensura's rule: the summoned obeys who has {@code times} its EP. */
    public static boolean obeys(double caller, double called, double times) {
        return caller >= called * times;
    }

    /** The EP of a caller whose hold on {@code called} is to be as {@code holds} says. */
    public static double caller(double called, double times, boolean holds) {
        return called * times * (holds ? 1.1 : 0.4);
    }

    /** The demon a night caller reaches for: the weakest kind worth fearing for the strongest player near. */
    public static int demonFor(double playerEp) {
        return playerEp < 40_000 ? 0 : playerEp < 500_000 ? 1 : 2;
    }

    /** What a fulfilled wish adds to the most EP of the one who fulfilled it. */
    public static double payment(double ep, double share) {
        return Math.max(300, Math.min(20_000, ep * share));
    }

    /** The place in {@code eps}, sorted upwards, of the strongest that is no stronger than {@code most}; 0 if all are. */
    public static int strongest(double[] eps, double most) {
        int at = 0;
        for (int i = 0; i < eps.length; i++) {
            if (eps[i] <= most) {
                at = i;
            }
        }
        return at;
    }

    /** A share of people, the same ones every time: their id decides. */
    public static boolean chosen(long idBits, long salt, double share) {
        long h = (idBits ^ salt) * 0x9E3779B97F4A7C15L;
        h ^= h >>> 32;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53 < share;
    }
}
