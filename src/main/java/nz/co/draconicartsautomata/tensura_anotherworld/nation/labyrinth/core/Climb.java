package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core;

import java.util.List;
import java.util.Random;

/** What a way through a labyrinth is worth, and how far those come who go in unseen. */
public final class Climb {
    /** Floors from one guardian to the next, and from one place to begin at to the next. */
    public static final int STRETCH = 5;
    public static final int MONSTER = 5;

    private Climb() {
    }

    public static boolean guarded(int floor) {
        return floor % STRETCH == 0;
    }

    /** Points for a floor passed: more for a guardian's, and up to 50 for being quick. */
    public static int points(int floor, long seconds) {
        return (guarded(floor) ? 250 : 100) + (int) Math.max(0, Math.min(50, (360 - seconds) / 6));
    }

    /** Where one may begin: the first floor, and below every guardian passed, as far as the labyrinth goes. */
    public static List<Integer> starts(int passed, int floors) {
        List<Integer> out = new java.util.ArrayList<>();
        for (int f = 1; f <= floors && f - 1 <= passed; f += STRETCH) out.add(f);
        return out;
    }

    /** How many floors a visiting adventurer passes, at least one. */
    public static int visitor(Random random, int floors) {
        int passed = 1;
        while (passed < floors && random.nextDouble() < (guarded(passed + 1) ? 0.6 : 0.88)) passed++;
        return passed;
    }

    /** What a visitor's way is worth. */
    public static int points(Random random, int passed) {
        int out = 0;
        for (int f = 1; f <= passed; f++) out += points(f, 60 + random.nextInt(300)) + MONSTER * random.nextInt(4);
        return out;
    }
}
