package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

/**
 * A True Dragon's lair, without the game: a round floor with a broken wall about it, four ways up and a nest in the
 * middle. Everything is told by where it is, whose it is and the lair's seed, so it needs no drawing.
 */
public final class LairShape {
    /** The open floor's radius, the wall's outer edge, how far the ways up reach, how high it is open, how deep it goes. */
    public static final int FLOOR = 24, WALL = 30, OUT = 50, HIGH = 26, DEEP = 60;
    /** How far a way goes to either side of its middle. */
    private static final int WAY = 2;

    /** What stands somewhere: NONE leaves the world as it is, a STEP_ is a stair on that side, BASE is filled where the ground isn't. */
    public enum Part {
        NONE, AIR, FLOOR_STONE, SCAR, WALL_STONE, ROD, NEST, GLASS, CHEST, CRADLE, STEP_EAST, STEP_SOUTH, STEP_WEST, STEP_NORTH, BASE
    }

    /** Whose it is: how many spires the wall has, how high the least and how much more the highest, how pointed they are, and whether it hangs in the void. */
    public enum Look {
        STORM(28, 5, 17, 0.6, false), FROST(44, 5, 18, 0.9, false), FLAME(12, 5, 8, 0.3, false), STAR(16, 3, 20, 1.2, true);

        final int spires, least, more;
        final double sharp;
        public final boolean floats;

        Look(int spires, int least, int more, double sharp, boolean floats) {
            this.spires = spires;
            this.least = least;
            this.more = more;
            this.sharp = sharp;
            this.floats = floats;
        }
    }

    private final long seed;
    private final Look look;

    public LairShape(long seed, Look look) {
        this.seed = seed;
        this.look = look;
    }

    /** What stands at x, z from its middle and y above its floor (0: where one stands, -1: the floor). */
    public Part at(int x, int y, int z) {
        double r = Math.sqrt(x * x + z * z);
        int along = Math.max(Math.abs(x), Math.abs(z));
        boolean way = Math.min(Math.abs(x), Math.abs(z)) <= WAY;
        if (way && along > WALL - 2) return way(x, y, z, along);
        if (r > WALL - 1.5 + 1.5 * smooth(Math.atan2(z, x) * 6 / Math.PI + 6, 3)) return Part.NONE;
        if (y < -1) return look.floats && r > WALL * Math.sqrt(Math.max(0, 1 + (y + 1) / 22.0)) - 3 * noise(x, z, 14) ? Part.NONE : Part.BASE;
        if (y == -1) return scar(x, z, r) ? Part.SCAR : Part.FLOOR_STONE;
        if (x == 0 && z == 0 && y == 0) return Part.CRADLE;
        if (r < 9) {
            Part nest = nest(x, y, z, r);
            if (nest != Part.NONE) return nest;
        }
        int wall = way ? 0 : wall(x, z);
        if (y < wall) return Part.WALL_STONE;
        if (y == wall && wall > 9 && peak(x, z)) return Part.ROD;
        return y <= HIGH ? Part.AIR : Part.NONE;
    }

    /** A stair down from the wall's gap, as far as it must go to meet the land. */
    private Part way(int x, int y, int z, int along) {
        int top = WALL - 2 - along;                                                       // -1 beside the floor
        if (along > OUT || y > top + 4) return Part.NONE;
        if (y > top) return Part.AIR;
        if (y < top) return look.floats && y < top - 2 ? Part.NONE : Part.BASE;
        if (Math.abs(x) > Math.abs(z)) return x > 0 ? Part.STEP_EAST : Part.STEP_WEST;
        return z > 0 ? Part.STEP_SOUTH : Part.STEP_NORTH;
    }

    /** How high the wall stands there: spires, highest in the middle of its band. */
    private int wall(int x, int z) {
        double r = Math.sqrt(x * x + z * z);
        if (r < FLOOR) return 0;
        double half = look.spires / 2.0, a = Math.atan2(z, x) * half / Math.PI + half, i = Math.floor(a);
        double spire = look.least + look.more * noise((int) i, 0, 7), off = Math.abs(a - i - 0.5) * 2;
        double in = Math.max(0, 1 - Math.abs(r - (FLOOR + WALL - 1) / 2.0) / 3.5);
        return (int) Math.max(1, Math.round(spire * (0.3 + 0.7 * in) * (1 - look.sharp * off * off) + 1.5 * noise(x, z, 9)));
    }

    /** No column beside it is higher. */
    private boolean peak(int x, int z) {
        int here = wall(x, z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) if ((dx != 0 || dz != 0) && wall(x + dx, z + dz) >= here) return false;
        }
        return true;
    }

    /** A ring of metal and lightning-glass about the cradle, open to the four ways, with two chests. */
    private Part nest(int x, int y, int z, double r) {
        if (y == 0 && Math.abs(x) == 4 && x == z) return Part.CHEST;
        if (r < 6.2 || r > 8.4 || Math.min(Math.abs(x), Math.abs(z)) <= 1) return Part.NONE;
        int high = 1 + (r > 6.8 && r < 7.9 ? 1 : 0) + (noise(x, z, 4) > 0.8 ? 1 : 0);
        return y >= high ? Part.NONE : noise(x, z, 5 + y) > 0.75 ? Part.GLASS : Part.NEST;
    }

    /** Where its element ran over the floor: crooked, broken lines out from the middle. */
    private boolean scar(int x, int z, double r) {
        if (r < 3) return false;
        double a = Math.atan2(z, x) * 7 / Math.PI + 7 + 1.2 * (smooth(r / 3, 11) - 0.5), i = Math.rint(a) % 14;
        return Math.abs(a - Math.rint(a)) * r * Math.PI / 7 < 0.6 && noise((int) i, (int) (r / 6), 12) > 0.35;
    }

    /** 0 to 1 by place: for the mix of stones too. */
    public double noise(int x, int z, int salt) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h = (h ^ h >>> 32) * 0xD6E8FEB86659FD93L;
        h = (h ^ h >>> 32) * 0xD6E8FEB86659FD93L;
        return ((h ^ h >>> 32) >>> 11) * 0x1.0p-53;
    }

    private double smooth(double at, int salt) {
        int i = (int) Math.floor(at);
        double t = at - i, s = t * t * (3 - 2 * t);
        return noise(i, 0, salt) * (1 - s) + noise(i + 1, 0, salt) * s;
    }
}
