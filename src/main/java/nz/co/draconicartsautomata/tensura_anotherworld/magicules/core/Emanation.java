package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

/**
 * How strong creatures saturate a chunk. Pure maths, no game state.
 *
 * <p>A chunk's <em>target</em> offset comes from the summed EP of the creatures in it; the stored offset
 * moves towards that target a fraction per update - quickly when rising, slowly when falling - so a
 * dragon's lair stays saturated for a while after it leaves.
 */
public final class Emanation {
    private Emanation() {
    }

    /**
     * Offset a chunk heads towards for the given summed EP: {@code scale * sumEp^exponent}, zero below
     * {@code minEp}. With the defaults (50, 0.5): 10k EP -> +5,000; 1M EP -> +50,000; 100M EP -> +500,000.
     */
    public static double target(double sumEp, double minEp, double scale, double exponent) {
        if (sumEp < minEp || sumEp <= 0) return 0;
        return scale * Math.pow(sumEp, exponent);
    }

    /**
     * The offset after {@code steps} updates of moving towards {@code target}: each update closes
     * {@code growth} (rising) or {@code decay} (falling) of the remaining gap. Offsets under 1 snap to 0.
     */
    public static double step(double offset, double target, double growth, double decay, long steps) {
        if (steps <= 0) return offset;
        double rate = target > offset ? growth : decay;
        double kept = Math.pow(1 - rate, steps);
        double next = target + (offset - target) * kept;
        return next < 1 ? 0 : next;
    }

    /**
     * New base maximum for a chunk whose base currently includes {@code applied} of our offset.
     * Clamped to {@code [floor, cap]}; if the base no longer contains our offset (Tensura reset the chunk),
     * the old offset is not subtracted.
     */
    public static double rebase(double base, double applied, double offset, double floor, double cap) {
        double without = base - applied >= floor ? base - applied : base;
        return Math.max(floor, Math.min(cap, without + offset));
    }

    /** Ticks of work a machine does per game tick at {@code density}, relative to {@code reference}. */
    public static double speed(double density, double reference) {
        if (density <= 0 || reference <= 0) return 0;
        return density / reference;
    }
}
