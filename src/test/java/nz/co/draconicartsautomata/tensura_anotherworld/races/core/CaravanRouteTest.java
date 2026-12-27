package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import nz.co.draconicartsautomata.tensura_anotherworld.races.core.CaravanRoute.Spot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaravanRouteTest {
    private static final Spot HERE = new Spot(0, 0), NEAR = new Spot(300, 0), FAR = new Spot(0, 900), AWAY = new Spot(9_000, 0);

    @Test
    void goesStraightThereAndNoFurther() {
        assertEquals(new Spot(3, 4), CaravanRoute.step(HERE, new Spot(30, 40), 5));
        assertEquals(NEAR, CaravanRoute.step(new Spot(299, 0), NEAR, 5));
    }

    @Test
    void campsFromDuskToFirstLight() {
        assertFalse(CaravanRoute.camps(6_000));
        assertTrue(CaravanRoute.camps(18_000));
        assertTrue(CaravanRoute.camps(24_000 * 7 + 13_000));
        assertFalse(CaravanRoute.camps(23_600));
    }

    @Test
    void movesOnRatherThanBack() {
        for (int i = 0; i < 20; i++)
            assertEquals(FAR, CaravanRoute.next(HERE, NEAR, List.of(HERE, NEAR, FAR, AWAY), 3_000, 4, new Random(i)));
        assertEquals(NEAR, CaravanRoute.next(HERE, NEAR, List.of(HERE, NEAR), 3_000, 4, new Random(1)), "back if there is nowhere else");
        assertNull(CaravanRoute.next(HERE, null, List.of(HERE, AWAY), 3_000, 4, new Random(1)));
    }

    @Test
    void moreStopsMoreCaravans() {
        assertEquals(0, CaravanRoute.wanted(1, 6));
        assertEquals(1, CaravanRoute.wanted(2, 6));
        assertEquals(4, CaravanRoute.wanted(12, 6));
        assertEquals(6, CaravanRoute.wanted(100, 6));
        assertEquals(0, CaravanRoute.wanted(100, 0));
    }
}
