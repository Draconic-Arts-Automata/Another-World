package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExposureTest {
    @Test
    void monstersGrowOnlyWhereItIsDenseAndFasterWhereDenser() {
        assertEquals(50, Exposure.grown(50, 14_999, 15_000, 10));
        assertEquals(60, Exposure.grown(50, 15_000, 15_000, 10));
        assertEquals(70, Exposure.grown(50, 30_000, 15_000, 10));
        assertEquals(90, Exposure.grown(50, 1_000_000, 15_000, 10), "four times as fast at most");
    }

    @Test
    void eliteFirstThenChampion() {
        assertEquals(0, Exposure.rank(1_799, 1_800, 5_400));
        assertEquals(1, Exposure.rank(1_800, 1_800, 5_400));
        assertEquals(2, Exposure.rank(5_400, 1_800, 5_400));
    }

    @Test
    void aStrongerHumanBearsMore() {
        assertFalse(Exposure.tooDense(30_000, 40_000, 0));
        assertTrue(Exposure.tooDense(46_000, 40_000, 1_000));
        assertFalse(Exposure.tooDense(46_000, 40_000, 10_000));
    }

    @Test
    void badAirBuildsUpAndLeavesFaster() {
        assertEquals(11, Exposure.bad(10, true, 60));
        assertEquals(60, Exposure.bad(60, true, 60));
        assertEquals(8, Exposure.bad(10, false, 60));
        assertEquals(0, Exposure.bad(1, false, 60));
    }
}
