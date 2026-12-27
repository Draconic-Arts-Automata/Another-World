package nz.co.draconicartsautomata.tensura_anotherworld.skills.core;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HoldLedgerTest {
    private static final UUID MICHAEL = new UUID(0, 1), RIVAL = new UUID(0, 2), ORC = new UUID(0, 3), OGRE = new UUID(0, 4);

    @Test
    void aHoldEndsOnce() {
        HoldLedger l = new HoldLedger();
        l.hold(ORC, MICHAEL);
        l.hold(OGRE, MICHAEL);
        assertTrue(l.holds(MICHAEL, ORC));
        assertEquals(MICHAEL, l.free(ORC));
        assertNull(l.free(ORC), "the second end finds nothing to give back");
        assertFalse(l.holds(MICHAEL, ORC));
        assertTrue(l.holds(MICHAEL, OGRE), "other holds stay");
    }

    @Test
    void anotherHolderTakesOver() {
        HoldLedger l = new HoldLedger();
        l.hold(ORC, MICHAEL);
        l.hold(ORC, RIVAL);
        assertFalse(l.holds(MICHAEL, ORC));
        assertTrue(l.holds(RIVAL, ORC));
        assertEquals(1, l.all().size());
    }
}
