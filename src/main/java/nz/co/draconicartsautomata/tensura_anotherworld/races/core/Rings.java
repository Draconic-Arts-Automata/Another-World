package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import java.util.ArrayList;
import java.util.List;

/** The order land is looked for in around a point: ring by ring outward. */
public final class Rings {
    /** Blocks from the middle. */
    public record Offset(int x, int z) {
    }

    private Rings() {
    }

    /** Every {@code step} blocks out to {@code radius}: the middle, then each square ring, west to east, north to south. */
    public static List<Offset> outward(int radius, int step) {
        List<Offset> out = new ArrayList<>();
        for (int r = 0; r <= radius; r += step) {
            for (int x = -r; x <= r; x += step) {
                for (int z = -r; z <= r; z += step) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == r) out.add(new Offset(x, z));
                }
            }
        }
        return out;
    }
}
