package nz.co.draconicartsautomata.tensura_anotherworld.nation.arena.core;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StandInRuleTest {
    private static final StandInRule RULE = new StandInRule(10, 0.1, 2, 0.5, List.of(new StandInRule.Skill(1000, 1), new StandInRule.Skill(100_000, 3)),
            List.of(new StandInRule.Weapon(0, "a"), new StandInRule.Weapon(5000, "b")));

    @Test
    void skillsCountByDegrees() {
        assertEquals(1, RULE.times(10), 1e-9);
        assertEquals(2, RULE.times(10_000), 1e-9);
        assertEquals(3, RULE.times(5_000_000), 1e-9);
        assertEquals(1, new StandInRule(10, 0.1, 0, 0, List.of(), List.of()).times(60_000), 1e-9);
    }

    @Test
    void theyLastAsLongAsTheFileSays() {
        assertEquals(8 * 1.5 * 10, RULE.health(8, 1.5, 100, 1), 1e-9);
        assertEquals(8 * 2 * 10, RULE.health(8, 9, 100, 1), 1e-9);              // nobody is hurt more than twice a second
        assertEquals(10, RULE.health(0.1, 1, 100, 1), 1e-9);
    }

    @Test
    void whatIsLeftOfABlowIsWhatTheFileSays() {
        DoubleUnaryOperator none = x -> x, half = x -> x / 2, wall = x -> 0;
        assertEquals(10, RULE.blow(100, none, 1), 1e-6);
        assertEquals(20, RULE.blow(100, half, 1), 1e-6);
        assertEquals(250, RULE.blow(100, wall, 1), 1e-6);                       // no blow of a million against somebody nothing hurts
        assertEquals("b", RULE.weapon(60_000));
    }

    /** With SlimePack's own numbers: three strengths each fight one like themselves, half the rival's blows landing. */
    @Test
    void oneJustAsStrongHurtsButFalls() throws IOException {
        StandInRule rule = StandInRule.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                Files.readString(Path.of("src/main/resources/data/tensura_anotherworld/nation/stand_in/match.json")))).getOrThrow();
        double[][] all = {{20, 7, 6000}, {100, 11, 60_000}, {400, 40, 1_000_000}};   // health, blow, EP
        for (double[] one : all) {
            double[] lost = new double[3];
            double[] near = {0.75, 1, 1.25 * 1.16};                                  // the weakest, an equal, the strongest in a final
            for (int i = 0; i < 3; i++) {
                double fight = rule.health(one[1], 1.6, one[2], near[i]) / (one[1] * 1.6);
                lost[i] = fight * 0.5 * rule.blow(one[0], x -> x * 0.2, near[i]) * 0.2 / one[0];
            }
            assertTrue(lost[0] > 0.08 && lost[1] > lost[0] && lost[2] > lost[1], one[2] + " EP: hurt by all of them, more by the stronger");
            assertTrue(lost[1] < 0.6 && lost[2] < 1.1, one[2] + " EP: beats an equal: " + lost[1] + ", " + lost[2]);
        }
    }
}
