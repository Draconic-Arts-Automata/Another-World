package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmanationTest {
    @Test
    void targetFollowsTheSquareRootOfEp() {
        assertEquals(5_000, Emanation.target(10_000, 1_000, 50, 0.5), 1e-6);
        assertEquals(50_000, Emanation.target(1_000_000, 1_000, 50, 0.5), 1e-6);
        assertEquals(0, Emanation.target(999, 1_000, 50, 0.5));
    }

    @Test
    void stepClosesTheGapAtTheRightRate() {
        assertEquals(200, Emanation.step(0, 10_000, 0.02, 0.005, 1), 1e-6);
        // two single steps equal one double step
        double twice = Emanation.step(Emanation.step(0, 10_000, 0.02, 0.005, 1), 10_000, 0.02, 0.005, 1);
        assertEquals(twice, Emanation.step(0, 10_000, 0.02, 0.005, 2), 1e-6);
        // falling uses the slower decay
        assertEquals(9_950, Emanation.step(10_000, 0, 0.02, 0.005, 1), 1e-6);
    }

    @Test
    void longAbsenceDecaysToZero() {
        assertEquals(0, Emanation.step(10_000, 0, 0.02, 0.005, 10_000));
        assertEquals(0, Emanation.step(0.5, 0, 0.02, 0.005, 1));
    }

    @Test
    void rebaseSwapsTheOldOffsetForTheNewOne() {
        assertEquals(1_500, Emanation.rebase(1_000, 500, 1_000, 0, 1_000_000), 1e-6);
        assertEquals(1_000_000, Emanation.rebase(1_000, 0, 5_000_000, 0, 1_000_000), 1e-6);
        // base was reset to 500 by Tensura: the stale offset of 2,000 is not subtracted
        assertEquals(1_500, Emanation.rebase(500, 2_000, 1_000, 0, 1_000_000), 1e-6);
    }

    @Test
    void speedScalesWithDensity() {
        assertEquals(0.1, Emanation.speed(500, 5_000), 1e-9);
        assertEquals(0, Emanation.speed(-10, 5_000));
        assertTrue(Emanation.speed(50_000, 5_000) > 9);
    }
}
