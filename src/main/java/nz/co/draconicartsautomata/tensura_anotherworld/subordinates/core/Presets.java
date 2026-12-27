package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import java.util.List;
import java.util.Locale;

/** Thought Communication's preset orders: which of a subordinate's presets matches the one its master names. */
public final class Presets {
    private Presets() {
    }

    /**
     * The subordinate preset that matches the master's: the first with the same name (case aside), else the one at the
     * same number; -1 if it has neither.
     */
    public static int matching(String name, int index, List<String> names) {
        String wanted = name.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < names.size(); i++) if (names.get(i).trim().toLowerCase(Locale.ROOT).equals(wanted)) return i;
        return index >= 0 && index < names.size() ? index : -1;
    }
}
