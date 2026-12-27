package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Climb;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Maze;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MazeTest {
    /** Walked block by block, two high: from where one arrives, the way out, the way down and every chest can be reached; and nobody gets outside. */
    @Test
    void everythingCanBeWalkedTo() {
        for (int cells = 4; cells <= 9; cells++) {
            for (long seed = 0; seed < 60; seed++) {
                for (boolean hall : new boolean[]{false, true}) {
                    Maze m = new Maze(cells, hall, 3, seed);
                    int size = m.size();
                    boolean[] been = new boolean[size * size];
                    Map<Maze.Part, Integer> touched = new EnumMap<>(Maze.Part.class);
                    ArrayDeque<Integer> todo = new ArrayDeque<>(List.of(3 * size + 3));
                    been[3 * size + 3] = true;
                    while (!todo.isEmpty()) {
                        int at = todo.poll(), x = at % size, z = at / size;
                        assertTrue(x > 0 && z > 0 && x < size - 1 && z < size - 1);
                        assertEquals(Maze.Part.FLOOR, m.at(x, 0, z));
                        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            int nx = x + d[0], nz = z + d[1], n = nz * size + nx;
                            Maze.Part p = m.at(nx, 1, nz);
                            if (been[n]) continue;
                            if (p == Maze.Part.AIR && m.at(nx, 2, nz) == Maze.Part.AIR) {
                                been[n] = true;
                                todo.add(n);
                            } else if (p == Maze.Part.CHEST || p == Maze.Part.OUT || p == Maze.Part.DOWN) {
                                been[n] = true;
                                touched.merge(p, 1, Integer::sum);
                            }
                        }
                    }
                    assertEquals(Map.of(Maze.Part.CHEST, 3, Maze.Part.OUT, 1, Maze.Part.DOWN, 1), touched, cells + " " + seed + " " + hall);
                    assertTrue(m.end != 0 && !m.lairs.contains(0) && !m.lairs.contains(m.end) && !m.lairs.isEmpty());
                }
            }
        }
    }

    /** A creature walks by whole blocks: floor(size + 1) of them have to be free. */
    @Test
    void everyoneFitsThroughTheDoors() {
        double[][] sizes = {{1.2, 4.8}, {5, 3.75}, {3, 2.5}, {2.5, 3}, {1.5 * 1.35, 2.6 * 1.35}, {1.5, 2}, {0.6, 1.8}, {0.6 * 1.25, 1.8 * 1.25}};
        for (double[] s : sizes) {
            double door = Maze.fit(s[0], s[1], false), hall = Maze.fit(s[0], s[1], true);
            assertTrue(Math.floor(s[0] * door + 1) <= 3 && Math.floor(s[1] * door + 1) <= 3 && door >= 0.55 && door <= hall && hall <= 1);
            assertTrue(Math.floor(s[0] * hall + 1) <= Maze.STEP - 1 && Math.floor(s[1] * hall + 1) <= Maze.HIGH - 1);
        }
        assertEquals(1, Maze.fit(1.5, 2.6, false));
        for (int cells = 4; cells <= 9; cells++) {
            Maze m = new Maze(cells, true, 4, 7);
            for (int i = 0; i < (cells < 6 ? 2 : 3); i++) {
                int c = m.guardian(i);
                assertTrue(c != 0 && c != m.end && !m.chests.contains(c) && (i == 0 || c == m.guardian(i - 1) + 1), cells + " " + i);
                for (int x = -2; x <= 2; x++) for (int y = 1; y < Maze.HIGH; y++) for (int z = -2; z <= 2; z++) assertEquals(Maze.Part.AIR, m.at(m.x(c) + x, y, m.z(c) + z));
            }
            assertTrue(new Maze(cells, false, 4, 7).lairs(2.5).stream().noneMatch(new Maze(cells, false, 4, 7).chests::contains));
        }
    }

    @Test
    void oneBeginsBelowTheGuardiansOnePassed() {
        assertEquals(List.of(1), Climb.starts(0, 5));
        assertEquals(List.of(1), Climb.starts(5, 5));
        assertEquals(List.of(1, 6), Climb.starts(5, 8));
        assertEquals(List.of(1, 6), Climb.starts(9, 30));
        assertEquals(List.of(1, 6, 11), Climb.starts(10, 30));
    }

    @Test
    void visitorsStayWithinTheLabyrinth() {
        Random random = new Random(1);
        double sum = 0;
        for (int i = 0; i < 2000; i++) {
            int d = Climb.visitor(random, 30);
            assertTrue(d >= 1 && d <= 30);
            assertTrue(Climb.points(random, d) >= 100 * d);
            sum += d;
        }
        assertTrue(sum / 2000 > 3 && sum / 2000 < 9, "about the first guardian: " + sum / 2000);
        assertEquals(1, Climb.visitor(random, 1));
        assertEquals(300, Climb.points(5, 0));
        assertEquals(100, Climb.points(4, 10_000));
    }
}
