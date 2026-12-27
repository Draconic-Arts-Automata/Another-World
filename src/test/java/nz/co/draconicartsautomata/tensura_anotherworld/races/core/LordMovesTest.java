package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LordMovesTest {
    @Test
    void phasesOnlyGoOn() {
        assertEquals(1, LordMoves.phase(600, 600, 1));
        assertEquals(2, LordMoves.phase(390, 600, 1));
        assertEquals(3, LordMoves.phase(190, 600, 1));
        assertEquals(3, LordMoves.phase(600, 600, 3), "healed, it stays as it was");
    }

    @Test
    void eachFurtherPlayerAddsHealth() {
        assertEquals(0, LordMoves.crowd(0, 0.6));
        assertEquals(0, LordMoves.crowd(1, 0.6));
        assertEquals(1.2, LordMoves.crowd(3, 0.6), 1e-9);
    }

    @Test
    void ringAndBeam() {
        assertTrue(LordMoves.onRing(10, 0, 0, 0, 10, 2));
        assertFalse(LordMoves.onRing(3, 0, 0, 0, 10, 2), "the middle is safe");
        assertTrue(LordMoves.onBeam(0, 8, 0, 0, Math.PI / 2, 20, 2));
        assertFalse(LordMoves.onBeam(0, -8, 0, 0, Math.PI / 2, 20, 2), "nothing behind it");
        assertFalse(LordMoves.onBeam(2, 8, 0, 0, Math.PI / 2, 20, 2));
    }

    @Test
    void theWaveHasAGap() {
        assertTrue(LordMoves.inWave(5, 0, 0, 0, 0, 5, 24, 6, 5));
        assertFalse(LordMoves.inWave(5, 6, 0, 0, 0, 5, 24, 6, 5), "in the gap");
        assertFalse(LordMoves.inWave(0, 0, 0, 0, 0, 5, 24, 6, 5), "it has passed");
    }

    @Test
    void theClosingRingStopsShort() {
        assertEquals(18, LordMoves.between(18, 4, 0, 60));
        assertEquals(11, LordMoves.between(18, 4, 30, 60));
        assertEquals(4, LordMoves.between(18, 4, 90, 60));
    }
}
