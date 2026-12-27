package nz.co.draconicartsautomata.tensura_anotherworld.skills.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkSetTest {
    @Test
    void aChunkIsItsOwnOnBothSidesOfZero() {
        ChunkSet set = new ChunkSet();
        assertTrue(set.add(-1, 5));
        assertFalse(set.add(-1, 5), "known already");
        assertTrue(set.contains(-1, 5));
        assertFalse(set.contains(31, 5), "same place in the next region");
        assertFalse(set.contains(5, -1));
        assertTrue(ChunkSet.has(set.region(-1, 0), 31, 5), "by its place in the region");
        assertEquals(1, set.all().size());
    }

    @Test
    void everyChunkOfARegionHasItsBit() {
        ChunkSet set = new ChunkSet();
        for (int x = -32; x < 0; x++) for (int z = 32; z < 64; z++) assertTrue(set.add(x, z));
        assertEquals(1, set.all().size());
        for (long word : set.region(-1, 1)) assertEquals(-1L, word);
        assertEquals(0, set.region(0, 0)[0]);
    }

    @Test
    void keysOfRegionsDiffer() {
        assertTrue(ChunkSet.key(-1, 0) != ChunkSet.key(0, -1));
        assertTrue(ChunkSet.key(3, -7) != ChunkSet.key(-7, 3));
    }
}
