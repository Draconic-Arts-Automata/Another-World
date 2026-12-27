package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import java.util.EnumMap;
import java.util.Map;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LairShape.Part;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LairShapeTest {
    @Test
    void everyLairIsWhole() {
        for (long seed = 1; seed <= 40; seed++) {
            LairShape.Look look = LairShape.Look.values()[(int) (seed % 4)];
            LairShape lair = new LairShape(seed * 7919, look);
            Map<Part, Integer> count = new EnumMap<>(Part.class);
            for (int x = -LairShape.OUT; x <= LairShape.OUT; x++) {
                for (int z = -LairShape.OUT; z <= LairShape.OUT; z++) {
                    for (int y = -1; y <= LairShape.HIGH; y++) count.merge(lair.at(x, y, z), 1, Integer::sum);
                    boolean floor = x * x + z * z < LairShape.FLOOR * LairShape.FLOOR;
                    if (floor) assertTrue(lair.at(x, -1, z) == Part.FLOOR_STONE || lair.at(x, -1, z) == Part.SCAR, "a whole floor");
                    if (floor && x * x + z * z > 81) assertEquals(Part.AIR, lair.at(x, 0, z), "room to fight");
                }
            }
            assertEquals(1, count.get(Part.CRADLE));
            assertEquals(2, count.get(Part.CHEST));
            if (look != LairShape.Look.FLAME) assertTrue(count.getOrDefault(Part.ROD, 0) > 0, "a spire to strike");
            for (Part way : new Part[]{Part.STEP_EAST, Part.STEP_SOUTH, Part.STEP_WEST, Part.STEP_NORTH}) assertTrue(count.get(way) >= 5, "a way up");
        }
    }

    @Test
    void theWaysLeadIn() {
        LairShape lair = new LairShape(3, LairShape.Look.STORM);
        for (int x = 1; x < 29; x++) assertEquals(Part.AIR, lair.at(x, 0, 0), "nothing in the way at " + x);
        assertEquals(Part.STEP_EAST, lair.at(29, -1, 0));
        assertEquals(Part.STEP_EAST, lair.at(35, -7, 1));
        assertEquals(Part.AIR, lair.at(35, -6, 1));
        assertEquals(Part.BASE, lair.at(35, -8, 1));
        assertNotEquals(Part.STEP_EAST, lair.at(LairShape.OUT + 1, -23, 0));
    }

    @Test
    void theStarsLairHangs() {
        LairShape star = new LairShape(5, LairShape.Look.STAR), storm = new LairShape(5, LairShape.Look.STORM);
        assertEquals(Part.BASE, star.at(0, -8, 0));
        assertEquals(Part.NONE, star.at(0, -30, 0));
        assertEquals(Part.NONE, star.at(27, -20, 5), "narrower below");
        assertEquals(Part.BASE, storm.at(0, -30, 0));
        assertEquals(Part.STEP_EAST, star.at(35, -7, 1));
        assertEquals(Part.NONE, star.at(35, -10, 1), "a stair in the air");
    }
}
