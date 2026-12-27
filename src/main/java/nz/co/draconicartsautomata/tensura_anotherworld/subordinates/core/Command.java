package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import java.util.Locale;
import java.util.Optional;

/**
 * What a master can tell a subordinate to do, beside switching presets: where to be, and how it treats others (its
 * stance: Tensura's behaviour, by Tensura's number).
 */
public enum Command {
    FOLLOW, STAY, GUARD, PATROL,
    /** Attacks nobody. */
    PASSIVE(1),
    /** Fights whoever attacks it or its master. */
    NEUTRAL(0),
    /** Also fights whoever goes for its master's side. */
    PROTECT(3),
    /** Attacks on sight. */
    AGGRESSIVE(2);

    private final int stance;

    Command() {
        this(-1);
    }

    Command(int stance) {
        this.stance = stance;
    }

    /** Whether it sets the stance (else: where to be). */
    public boolean isStance() {
        return stance >= 0;
    }

    /** Tensura's number for the stance. */
    public int stance() {
        return stance;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Command> byId(String id) {
        for (Command c : values()) if (c.id().equals(id)) return Optional.of(c);
        return Optional.empty();
    }

    /** The stance with Tensura's number (neutral for one it doesn't know). */
    public static Command ofStance(int stance) {
        for (Command c : values()) if (c.isStance() && c.stance == stance) return c;
        return NEUTRAL;
    }
}
