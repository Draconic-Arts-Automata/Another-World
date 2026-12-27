package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

/** When an elemental lord offers a contract instead of fighting to its end. */
public final class ContractTerms {
    /** Spirit levels as Tensura counts them: 1 lesser, 2 medium, 3 greater, 4 lord. */
    public static final int GREATER = 3;

    private ContractTerms() {
    }

    /**
     * Whether a lord would bind itself to someone.
     *
     * @param held        contracts they hold already
     * @param max         how many one may hold
     * @param sameElement whether one of those is with this element's lord
     * @param spirit      the level of the spirit of this element that dwells in them (0: none)
     * @param stage       their stage if they are an elemental of this element themselves (0: they aren't)
     */
    public static boolean worthy(int held, int max, boolean sameElement, int spirit, int stage) {
        return held < max && !sameElement && (spirit >= GREATER || stage >= GREATER);
    }

    /** Whether a blow comes so soon after the offer (three seconds) that it belongs to the fight and is no answer. */
    public static boolean stillSwinging(long now, long offerUntil, int waitSeconds) {
        return now < offerUntil - waitSeconds * 20L + Math.min(60, waitSeconds * 10L);
    }

    /** The least health a blow from someone worthy leaves it, before it has made its offer. */
    public static float floor(float maxHealth, double share) {
        return (float) Math.max(1, maxHealth * share);
    }
}
