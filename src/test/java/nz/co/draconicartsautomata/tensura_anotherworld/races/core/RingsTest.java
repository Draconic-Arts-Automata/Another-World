package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import nz.co.draconicartsautomata.tensura_anotherworld.races.core.Rings.Offset;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Landings must stay where they always were: the first land in this order is the one taken. */
class RingsTest {
    @Test
    void looksInTheMiddleThenRingByRing() {
        assertEquals(List.of(new Offset(0, 0),
                new Offset(-16, -16), new Offset(-16, 0), new Offset(-16, 16), new Offset(0, -16), new Offset(0, 16),
                new Offset(16, -16), new Offset(16, 0), new Offset(16, 16)), Rings.outward(16, 16));
    }

    @Test
    void looksEverywhereOnceNeverBackInward() {
        List<Offset> all = Rings.outward(128, 16);
        assertEquals(17 * 17, all.size());
        assertEquals(all.size(), new HashSet<>(all).size());
        int ring = 0;
        for (Offset o : all) {
            int r = Math.max(Math.abs(o.x()), Math.abs(o.z()));
            assertEquals(ring, Math.min(ring, r));
            ring = r;
        }
    }
}
