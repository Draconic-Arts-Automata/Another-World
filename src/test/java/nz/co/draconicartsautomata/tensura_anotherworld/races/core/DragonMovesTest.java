package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DragonMovesTest {
    @Test
    void turnsTheShortWay() {
        assertEquals(0.1, DragonMoves.turn(0, 1, 0.1), 1e-9);
        assertEquals(3.15, DragonMoves.turn(3.1, -3.1, 0.05), 1e-9);
        assertEquals(1, DragonMoves.turn(0.95, 1, 0.1), 1e-9);
    }

    @Test
    void seesWhatIsBeforeIt() {
        assertTrue(DragonMoves.inCone(5, 1, 0, 0, 0, 9, 0.7));
        assertFalse(DragonMoves.inCone(-5, 1, 0, 0, 0, 9, 0.7));
        assertFalse(DragonMoves.inCone(12, 0, 0, 0, 0, 9, 0.7));
        assertTrue(DragonMoves.inCone(-5, 0.5, 0, 0, -Math.PI, 9, 0.7), "over the seam");
    }

    @Test
    void theEyesOfTheStormAreOnItsFloor() {
        Random random = new Random(5);
        for (int n = 0; n < 200; n++) {
            List<DragonMoves.Spot> eyes = DragonMoves.eyes(3, 24, 3.5, random::nextDouble);
            for (DragonMoves.Spot a : eyes) {
                assertTrue(Math.hypot(a.x(), a.z()) <= 24 - 3.5 + 1e-9);
                for (DragonMoves.Spot b : eyes) assertTrue(a == b || Math.hypot(a.x() - b.x(), a.z() - b.z()) > 7);
            }
        }
    }

    @Test
    void aCappedDragonIsAsHardToBeat() {
        assertEquals(1, DragonMoves.share(3000, 3000, 1, 0.6));
        assertEquals(1024 / 3000.0, DragonMoves.share(1024, 3000, 1, 0.6), 1e-9);
        assertEquals(1024 / 3000.0 / 1.6, DragonMoves.share(1024, 3000, 2, 0.6), 1e-9);
        assertEquals(14, DragonMoves.dive(0, 14, 1));
        assertEquals(1, DragonMoves.dive(0.5, 14, 1));
    }

    @Test
    void aRingOfIceHasItsGaps() {
        assertTrue(DragonMoves.inGap(5, 0, 0, 0, 0.1, 3, 0.38));
        assertFalse(DragonMoves.inGap(5, 5, 0, 0, 0.1, 3, 0.38));
        assertTrue(DragonMoves.inGap(Math.cos(0.1 + Math.PI * 4 / 3), Math.sin(0.1 + Math.PI * 4 / 3), 0, 0, 0.1, 3, 0.38));
        int struck = 0;
        for (double at = 0; at <= 24; at += 0.35) if (DragonMoves.passes(7, 7, 0, 0, at - 0.35, at)) struck++;
        assertTrue(struck > 0, "it passes over everyone");
    }

    @Test
    void theFloorBurnsSliceBySlice() {
        int[] odd = new int[2];
        for (int i = 0; i < 360; i++) {
            double a = Math.toRadians(i + 0.5);
            int s = DragonMoves.slice(Math.cos(a), Math.sin(a), 0, 0, 1, 8);
            assertTrue(s >= 0 && s < 8);
            odd[s % 2]++;
        }
        assertEquals(180, odd[0], 4);
        assertEquals(0, DragonMoves.slice(Math.cos(1.01), Math.sin(1.01), 0, 0, 1, 8));
        assertEquals(7, DragonMoves.slice(Math.cos(0.99), Math.sin(0.99), 0, 0, 1, 8));
    }
}
