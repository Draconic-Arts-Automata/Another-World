package nz.co.draconicartsautomata.tensura_anotherworld.summons.core;

import java.util.Locale;

/** What somebody calls a demon or a spirit for. */
public enum Wish {
    /** Keep the caller alive through three waves: pillagers at a village, monsters at the labyrinth. */
    PROTECT(true),
    /** Kill one beast. */
    SLAY(true),
    /** Beat what another caller has summoned. */
    DUEL(true),
    /** Stay with the wounded until they stand up again. Asked of spirits only. */
    MEND(false);

    private final boolean ofDemons;

    Wish(boolean ofDemons) {
        this.ofDemons = ofDemons;
    }

    public boolean askedOf(boolean demon) {
        return !demon || ofDemons;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
