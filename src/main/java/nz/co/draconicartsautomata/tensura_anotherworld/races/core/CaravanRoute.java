package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.random.RandomGenerator;

/** The way a caravan goes: straight across country from stop to stop by day, resting at night. */
public final class CaravanRoute {
    public record Spot(double x, double z) {
        public double distance(Spot o) {
            return Math.hypot(x - o.x, z - o.z);
        }
    }

    private CaravanRoute() {
    }

    /** {@code blocks} further from {@code at} towards {@code to}, not past it. */
    public static Spot step(Spot at, Spot to, double blocks) {
        double far = at.distance(to);
        if (far <= blocks) return to;
        return new Spot(at.x + (to.x - at.x) * blocks / far, at.z + (to.z - at.z) * blocks / far);
    }

    /** Whether they camp at this time of day (0-23999): from dusk to first light. */
    public static boolean camps(long dayTime) {
        long t = Math.floorMod(dayTime, 24_000L);
        return t >= 12_500 && t < 23_500;
    }

    /**
     * The next stop: one of the {@code choice} nearest within {@code range}, other than where they are and, if there is
     * another, where they came from ({@code last}); null if there is none.
     */
    public static Spot next(Spot here, Spot last, List<Spot> stops, double range, int choice, RandomGenerator random) {
        List<Spot> open = new ArrayList<>(stops.stream().filter(s -> s.distance(here) > 64 && s.distance(here) <= range).toList());
        if (last != null && open.stream().anyMatch(s -> s.distance(last) > 64)) open.removeIf(s -> s.distance(last) <= 64);
        if (open.isEmpty()) return null;
        open.sort(Comparator.comparingDouble(here::distance));
        return open.get(random.nextInt(Math.min(choice, open.size())));
    }

    /** How many caravans are on the road where so many stops are known: one for every three, up to {@code most}. */
    public static int wanted(int stops, int most) {
        return stops < 2 ? 0 : Math.min(most, Math.max(1, stops / 3));
    }
}
