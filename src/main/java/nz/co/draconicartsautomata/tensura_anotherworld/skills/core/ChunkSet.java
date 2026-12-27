package nz.co.draconicartsautomata.tensura_anotherworld.skills.core;

import java.util.HashMap;
import java.util.Map;

/**
 * Which chunks someone has been to, kept as bits by region (32 x 32 chunks: 1024 bits in 16 longs), so that a world walked through for years
 * stays small.
 */
public final class ChunkSet {
    public static final int WORDS = 16;
    private final Map<Long, long[]> regions = new HashMap<>();

    /** A region's key. */
    public static long key(int regionX, int regionZ) {
        return (long) regionX << 32 | regionZ & 0xFFFFFFFFL;
    }

    /** The place of a chunk in its region's bits. */
    public static int bit(int chunkX, int chunkZ) {
        return (chunkZ & 31) << 5 | chunkX & 31;
    }

    public static boolean has(long[] region, int chunkX, int chunkZ) {
        int bit = bit(chunkX, chunkZ);
        return (region[bit >> 6] >>> (bit & 63) & 1) != 0;
    }

    /** Adds a chunk; whether it is new. */
    public boolean add(int chunkX, int chunkZ) {
        long[] region = regions.computeIfAbsent(key(chunkX >> 5, chunkZ >> 5), k -> new long[WORDS]);
        if (has(region, chunkX, chunkZ)) return false;
        int bit = bit(chunkX, chunkZ);
        region[bit >> 6] |= 1L << (bit & 63);
        return true;
    }

    public boolean contains(int chunkX, int chunkZ) {
        return has(region(chunkX >> 5, chunkZ >> 5), chunkX, chunkZ);
    }

    /** A region's bits (all unset if nobody was there); not to be changed. */
    public long[] region(int regionX, int regionZ) {
        return regions.getOrDefault(key(regionX, regionZ), new long[WORDS]);
    }

    public Map<Long, long[]> all() {
        return regions;
    }
}
