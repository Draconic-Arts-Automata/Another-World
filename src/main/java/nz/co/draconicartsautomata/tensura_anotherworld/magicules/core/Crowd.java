package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import java.util.ArrayList;
import java.util.List;

/** Where the monsters of a level are, looked at now and then: whether one more would make a crowd of one spot. */
public final class Crowd {
    private final List<double[]> places = new ArrayList<>();

    public void add(double x, double y, double z) {
        places.add(new double[]{x, y, z});
    }

    /** Whether {@code most} or more are within {@code radius} blocks to the sides and half of that up and down (caves below don't count). */
    public boolean full(double x, double y, double z, double radius, int most) {
        int n = 0;
        for (double[] p : places) {
            double dx = p[0] - x, dz = p[2] - z;
            if (Math.abs(p[1] - y) <= radius / 2 && dx * dx + dz * dz <= radius * radius && ++n >= most) return true;
        }
        return most <= 0;
    }
}
