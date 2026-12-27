package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** The soul-grade ladder: pure lookups over the loaded grades. */
public final class Ladder {
    /** Skills a soul that has never reincarnated may carry into its first rebirth. */
    public static final int FIRST_LOCKS = 1;

    private final List<Grade> grades;

    public Ladder(Collection<Grade> grades) {
        this.grades = new ArrayList<>(grades);
        this.grades.sort(Comparator.comparingInt(Grade::grade));
    }

    /** The grade a soul at {@code current} climbs to next, if any. */
    public Optional<Grade> next(int current) {
        return grades.stream().filter(g -> g.grade() > current).findFirst();
    }

    /** Skills a soul at {@code current} may lock. */
    public int locks(int current) {
        int locks = FIRST_LOCKS;
        for (Grade g : grades) if (g.grade() <= current) locks = g.locks();
        return locks;
    }

    /** Total permanent EP bonus of every grade up to {@code current}. */
    public double bonus(int current) {
        double sum = 0;
        for (Grade g : grades) if (g.grade() <= current) sum += g.epBonus();
        return sum;
    }

    /** Requirement report: what's still missing for {@code next} with {@code locked} skills carried (each taking
     * {@code share} of the EP held), or empty when it can be reached. */
    public static List<String> missing(Grade next, double ep, Map<String, Integer> kills, int locked, double share) {
        List<String> out = new ArrayList<>();
        double needEp = next.minEp(locked, share);
        if (ep < needEp) out.add(String.format(Locale.ROOT, "EP %,.0f / %,.0f", ep, needEp));
        next.kills().forEach((entity, need) -> {
            int have = kills.getOrDefault(entity, 0);
            if (have < need) out.add(entity + " " + have + " / " + need);
        });
        return out;
    }
}
