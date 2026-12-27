package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * One floor of a labyrinth: {@code cells} x {@code cells} rooms, every one to be reached, the way down in the one farthest from where
 * one comes in. A guardian's hall is one open room with pillars instead.
 */
public final class Maze {
    /** A room with one of its walls; blocks from the floor to the roof. */
    public static final int STEP = 6, HIGH = 5;
    /** The most a creature may measure to find its way through a door (three by three), and to move about a guardian's hall. */
    private static final double DOOR = 2.9, HALL_WIDE = 4.9, HALL_HIGH = 3.9;

    public enum Part {
        FLOOR, WALL, ROOF, LAMP, AIR, OUT, DOWN, CHEST
    }

    public final int cells, end;
    public final boolean hall;
    /** Rooms with a chest, and rooms where monsters may be, the nearest to the start first. */
    public final List<Integer> chests, lairs;
    private final boolean[] east, south;

    public Maze(int cells, boolean hall, int mostChests, long seed) {
        this.cells = cells;
        this.hall = hall;
        Random random = new Random(seed);
        int n = cells * cells;
        east = new boolean[n];
        south = new boolean[n];
        if (hall) {
            Arrays.fill(east, true);
            Arrays.fill(south, true);
        } else {
            carve(random);
        }
        int[] far = distances();
        int last = 0;
        for (int i = 1; i < n; i++) if (far[i] > far[last]) last = i;
        end = last;
        if (!hall) {                                                             // a few more doors, so that there is more than one way
            for (int k = 0; k < cells; k++) {
                int c = random.nextInt(n);
                if (random.nextBoolean() && c % cells < cells - 1) east[c] = true;
                else if (c / cells < cells - 1) south[c] = true;
            }
        }
        List<Integer> rooms = new ArrayList<>();
        for (int i = 1; i < n; i++) if (i != end) rooms.add(i);
        lairs = rooms.stream().filter(i -> hall || far[i] > 1).sorted(Comparator.comparingInt(i -> far[i])).toList();
        chests = rooms.stream().sorted(Comparator.<Integer>comparingInt(this::doors).thenComparing(i -> -far[i])).limit(Math.max(0, mostChests)).toList();
    }

    private void carve(Random random) {
        boolean[] been = new boolean[cells * cells];
        ArrayDeque<Integer> way = new ArrayDeque<>(List.of(0));
        been[0] = true;
        while (!way.isEmpty()) {
            int at = way.peek();
            List<Integer> next = new ArrayList<>();
            if (at % cells > 0 && !been[at - 1]) next.add(at - 1);
            if (at % cells < cells - 1 && !been[at + 1]) next.add(at + 1);
            if (at >= cells && !been[at - cells]) next.add(at - cells);
            if (at / cells < cells - 1 && !been[at + cells]) next.add(at + cells);
            if (next.isEmpty()) {
                way.pop();
                continue;
            }
            int to = next.get(random.nextInt(next.size()));
            (Math.abs(to - at) == 1 ? east : south)[Math.min(to, at)] = true;
            been[to] = true;
            way.push(to);
        }
    }

    /** Whether one can walk between two rooms side by side. */
    public boolean open(int a, int b) {
        int first = Math.min(a, b), step = Math.abs(a - b);
        return step == cells ? south[first] : step == 1 && first % cells < cells - 1 && east[first];
    }

    private int doors(int c) {
        int doors = 0;
        for (int to : new int[]{c - 1, c + 1, c - cells, c + cells}) if (to >= 0 && to < cells * cells && open(c, to)) doors++;
        return doors;
    }

    /** Rooms walked through from the start to each; -1: not to be reached. */
    public int[] distances() {
        int[] far = new int[cells * cells];
        Arrays.fill(far, -1);
        far[0] = 0;
        ArrayDeque<Integer> todo = new ArrayDeque<>(List.of(0));
        while (!todo.isEmpty()) {
            int at = todo.poll();
            for (int to : new int[]{at - 1, at + 1, at - cells, at + cells}) {
                if (to < 0 || to >= far.length || far[to] >= 0 || !open(at, to)) continue;
                far[to] = far[at] + 1;
                todo.add(to);
            }
        }
        return far;
    }

    /** How far a creature of this size has to shrink to get about; 1: not at all. */
    public static double fit(double wide, double high, boolean guardian) {
        return Math.min(1, Math.min((guardian ? HALL_WIDE : DOOR) / wide, (guardian ? HALL_HIGH : DOOR) / high));
    }

    /** Where a guardian stands: rooms in the middle of the hall, side by side, clear of the pillars. */
    public int guardian(int index) {
        return cells / 2 * cells + Math.min(cells / 2 - 1 + index, cells - 1);
    }

    /** Rooms for a creature of this width: a wide one cannot get past a chest in the middle. */
    public List<Integer> lairs(double wide) {
        List<Integer> free = wide < 2 ? lairs : lairs.stream().filter(c -> !chests.contains(c)).toList();
        return free.isEmpty() ? lairs : free;
    }

    /** Blocks from one outer wall to the other. */
    public int size() {
        return cells * STEP + 1;
    }

    /** The middle block of a room, from the floor's corner. */
    public int x(int cell) {
        return cell % cells * STEP + STEP / 2;
    }

    public int z(int cell) {
        return cell / cells * STEP + STEP / 2;
    }

    /** What is at a block, from the floor's corner. */
    public Part at(int x, int y, int z) {
        int size = size();
        boolean wx = x % STEP == 0, wz = z % STEP == 0;
        if (x == 0 || z == 0 || x == size - 1 || z == size - 1) return Part.WALL;
        if (y == 0) return Part.FLOOR;
        int cell = z / STEP * cells + x / STEP;
        boolean middle = x == x(cell) && z == z(cell);
        if (y == HIGH) return middle ? Part.LAMP : Part.ROOF;
        if (wx && wz) return Part.WALL;
        if (wx || wz) {
            if (hall) return Part.AIR;
            boolean door = wx ? open(cell - 1, cell) && Math.abs(z % STEP - STEP / 2) <= 1 : open(cell - cells, cell) && Math.abs(x % STEP - STEP / 2) <= 1;
            return door && y < HIGH - 1 ? Part.AIR : Part.WALL;
        }
        if (y <= 2 && x == x(0) && z == 1) return Part.OUT;
        if (y <= 2 && middle && cell == end) return Part.DOWN;
        if (y == 1 && middle && chests.contains(cell)) return Part.CHEST;
        return Part.AIR;
    }
}
