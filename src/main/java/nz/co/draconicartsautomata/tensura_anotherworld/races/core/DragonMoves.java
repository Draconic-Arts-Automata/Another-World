package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/** Where a True Dragon goes and strikes, without the game (seen from above; angles in radians from +x toward +z). */
public final class DragonMoves {
    /** A place on the ground, from the middle of its lair. */
    public record Spot(double x, double z) {
    }

    private DragonMoves() {
    }

    /** {@code from} turned toward {@code to} by at most {@code most}, the short way round. */
    public static double turn(double from, double to, double most) {
        return from + Math.max(-most, Math.min(most, Math.IEEEremainder(to - from, Math.PI * 2)));
    }

    /** Within {@code reach} and {@code spread} to either side of the way it faces. */
    public static boolean inCone(double x, double z, double cx, double cz, double facing, double reach, double spread) {
        double dx = x - cx, dz = z - cz;
        return dx * dx + dz * dz <= reach * reach && Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - facing, Math.PI * 2)) <= spread;
    }

    /** Its height in a swoop from {@code high} down to {@code low} in the middle and up again, {@code t} from 0 to 1. */
    public static double dive(double t, double high, double low) {
        double u = 2 * t - 1;
        return low + (high - low) * u * u;
    }

    /** Eyes of the storm: places to stand, inside {@code arena} with their whole radius and apart from each other. */
    public static List<Spot> eyes(int count, double arena, double r, DoubleSupplier random) {
        List<Spot> out = new ArrayList<>();
        double turn = random.getAsDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            double a = turn + i * Math.PI * 2 / count, far = arena * 0.45 + random.getAsDouble() * (arena * 0.55 - r);
            out.add(new Spot(Math.cos(a) * far, Math.sin(a) * far));
        }
        return out;
    }

    /** In one of the {@code gaps} ways left open in a ring about the middle, the first of them toward {@code turn}, {@code half} to either side. */
    public static boolean inGap(double x, double z, double cx, double cz, double turn, int gaps, double half) {
        return Math.abs(Math.IEEEremainder(Math.atan2(z - cz, x - cx) - turn, Math.PI * 2 / gaps)) <= half;
    }

    /** Whether a ring moved from {@code was} to {@code now} blocks from the middle passes over someone there. */
    public static boolean passes(double x, double z, double cx, double cz, double was, double now) {
        double r = Math.hypot(x - cx, z - cz);
        return r > was - 0.4 && r <= now + 0.4;
    }

    /** Which of {@code count} equal slices about the middle a place is in, the first beginning at {@code turn}. */
    public static int slice(double x, double z, double cx, double cz, double turn, int count) {
        double a = (Math.atan2(z - cz, x - cx) - turn) / (Math.PI * 2);
        return Math.min(count - 1, (int) ((a - Math.floor(a)) * count));
    }

    /** The share of a blow's harm one takes that has {@code has} health but stands for {@code wanted}, more with each player after the first. */
    public static double share(double has, double wanted, int players, double each) {
        return Math.min(1, has / (wanted * (1 + LordMoves.crowd(players, each))));
    }
}
