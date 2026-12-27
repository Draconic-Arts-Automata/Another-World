package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

/** An elemental lord's fight without the game: its phases, its health by the crowd, and who stands in an attack's area (seen from above). */
public final class LordMoves {
    private LordMoves() {
    }

    /** 1 above two thirds of its health, 2 to one third, then 3; never back to an earlier one. */
    public static int phase(float health, float max, int was) {
        float share = max <= 0 ? 1 : health / max;
        return Math.max(was, share > 2 / 3F ? 1 : share > 1 / 3F ? 2 : 3);
    }

    /** How much more health it has than against one player. */
    public static double crowd(int players, double each) {
        return Math.max(0, players - 1) * each;
    }

    public static boolean inDisc(double x, double z, double cx, double cz, double r) {
        return (x - cx) * (x - cx) + (z - cz) * (z - cz) <= r * r;
    }

    /** On a ring's band, half a {@code width} to either side of {@code r}. */
    public static boolean onRing(double x, double z, double cx, double cz, double r, double width) {
        return Math.abs(Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz)) - r) <= width / 2;
    }

    /** On a beam from (cx, cz) at {@code angle} (radians from +x toward +z). */
    public static boolean onBeam(double x, double z, double cx, double cz, double angle, double length, double width) {
        double ahead = along(x, z, cx, cz, angle);
        return ahead >= 0 && ahead <= length && Math.abs(across(x, z, cx, cz, angle)) <= width / 2;
    }

    /** In a wave's front, now {@code at} blocks past the centre going {@code angle}; it has a gap to stand in, centred {@code gap} to its side. */
    public static boolean inWave(double x, double z, double cx, double cz, double angle, double at, double width, double gap, double gapWidth) {
        double side = across(x, z, cx, cz, angle);
        return Math.abs(along(x, z, cx, cz, angle) - at) <= 1.5 && Math.abs(side) <= width / 2 && Math.abs(side - gap) > gapWidth / 2;
    }

    /** How far a point is ahead of the centre, looking along the angle. */
    public static double along(double x, double z, double cx, double cz, double angle) {
        return (x - cx) * Math.cos(angle) + (z - cz) * Math.sin(angle);
    }

    /** How far a point is to the side of the centre, looking along the angle. */
    public static double across(double x, double z, double cx, double cz, double angle) {
        return -(x - cx) * Math.sin(angle) + (z - cz) * Math.cos(angle);
    }

    /** From {@code from} to {@code to} as {@code tick} goes from 0 to {@code ticks}. */
    public static double between(double from, double to, int tick, int ticks) {
        return from + (to - from) * Math.min(1, Math.max(0, tick / (double) ticks));
    }
}
