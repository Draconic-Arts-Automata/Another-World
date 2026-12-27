package nz.co.draconicartsautomata.tensura_anotherworld.nation.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DuesTest {
    @Test
    void theShareGrowsWithRank() {
        assertEquals(0, Dues.share(0, 8));
        assertEquals(4, Dues.share(1, 8));
        assertEquals(8, Dues.share(2, 8));
        assertEquals(12, Dues.share(3, 8));
        assertEquals(1, Dues.share(1, 1));                          // never less than one thing
    }

    @Test
    void aNewDayStartsOver() {
        Dues.Day day = new Dues.Day(4, 0, false).gives().gives().takesShare();
        assertEquals(2, day.on(4).gave());
        assertTrue(day.on(4).shared());
        assertEquals(0, day.on(5).gave());
        assertFalse(day.on(5).shared());
    }

    @Test
    void epCountsInThousands() {
        assertEquals(0, Dues.thousands(999));
        assertEquals(3, Dues.thousands(3000));
        assertEquals(10_000, Dues.thousands(5e9));
    }
}
