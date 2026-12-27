package nz.co.draconicartsautomata.tensura_anotherworld.skills.core;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who holds whom under Kingly Domination: each held creature and its one holder. A hold ends once; what a holder still
 * has reserved for a creature it no longer holds is to be given back.
 */
public final class HoldLedger {
    private final Map<UUID, UUID> holders = new HashMap<>();

    /** {@code target} is held by {@code holder} from now on (and by nobody else). */
    public void hold(UUID target, UUID holder) {
        holders.put(target, holder);
    }

    /** Ends the hold on {@code target}; who held it, or null if nobody did. */
    public UUID free(UUID target) {
        return holders.remove(target);
    }

    public boolean holds(UUID holder, UUID target) {
        return holder.equals(holders.get(target));
    }

    /** Every hold (held creature -> holder), as a copy. */
    public Map<UUID, UUID> all() {
        return Map.copyOf(holders);
    }
}
