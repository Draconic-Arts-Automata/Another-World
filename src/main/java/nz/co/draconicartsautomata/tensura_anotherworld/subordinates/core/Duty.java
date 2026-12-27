package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Where a subordinate has been told to be: nowhere in particular, guarding one spot, or walking a round of spots
 * (after the last it goes back to the first). {@code next} is the spot a patrol is making for.
 */
public record Duty(Kind kind, List<Spot> spots, int next) {
    public enum Kind {
        NONE, GUARD, PATROL;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind byId(String id) {
            for (Kind k : values()) if (k.id().equals(id)) return k;
            return NONE;
        }
    }

    public record Spot(int x, int y, int z) {
        double distance(double px, double py, double pz) {
            return Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z));
        }
    }

    public static final Duty NONE = new Duty(Kind.NONE, List.of(), 0);

    public Duty {
        spots = List.copyOf(spots);
        if (spots.isEmpty()) kind = Kind.NONE;
        next = spots.isEmpty() ? 0 : Math.floorMod(next, spots.size());
    }

    public static Duty guard(Spot spot) {
        return new Duty(Kind.GUARD, List.of(spot), 0);
    }

    /** One more spot on its round ({@code max} at most); a duty that is no patrol becomes one that starts here. */
    public Duty stop(Spot spot, int max) {
        if (kind != Kind.PATROL) return new Duty(Kind.PATROL, List.of(spot), 0);
        if (spots.size() >= max || spots.contains(spot)) return this;
        List<Spot> more = new ArrayList<>(spots);
        more.add(spot);
        return new Duty(kind, more, next);
    }

    /** It got to the spot it was making for (or can't): on to the next one. */
    public Duty onward() {
        return new Duty(kind, spots, next + 1);
    }

    /** Where it should be now. */
    public Spot spot() {
        return spots.get(next);
    }

    /** How far a place is from its post, or from the nearest stretch of its round. */
    public double distance(double x, double y, double z) {
        if (spots.isEmpty()) return 0;
        double best = spots.getFirst().distance(x, y, z);
        for (int i = 0; i < spots.size(); i++) best = Math.min(best, toStretch(spots.get(i), spots.get((i + 1) % spots.size()), x, y, z));
        return best;
    }

    private static double toStretch(Spot a, Spot b, double x, double y, double z) {
        double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z(), len = dx * dx + dy * dy + dz * dz;
        double t = len == 0 ? 0 : Math.max(0, Math.min(1, ((x - a.x()) * dx + (y - a.y()) * dy + (z - a.z()) * dz) / len));
        double px = a.x() + t * dx - x, py = a.y() + t * dy - y, pz = a.z() + t * dz - z;
        return Math.sqrt(px * px + py * py + pz * pz);
    }
}
