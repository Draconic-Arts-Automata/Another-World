package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrowdTest {
    @Test
    void onlyThoseNearCount() {
        Crowd c = new Crowd();
        assertFalse(c.full(0, 64, 0, 32, 1), "nobody there");
        assertTrue(c.full(0, 64, 0, 32, 0), "none allowed");
        c.add(10, 64, 0);
        c.add(0, 70, -31);
        c.add(30, 64, 30);                 // farther than 32
        c.add(0, 40, 0);                   // in a cave below
        assertTrue(c.full(0, 64, 0, 32, 2));
        assertFalse(c.full(0, 64, 0, 32, 3));
    }
}
