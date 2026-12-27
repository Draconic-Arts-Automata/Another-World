package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GrowthRulesTest {
    private static GrowthRule find(String line, String key) {
        return GrowthRules.all().stream().filter(r -> r.line().equals(line) && r.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void oneRulePerLineAndSkill() {
        Set<String> seen = new HashSet<>();
        for (GrowthRule r : GrowthRules.all()) assertTrue(seen.add(r.line() + "/" + r.key()), r.line() + " " + r.key() + " twice (config keys clash)");
        for (GrowthRule r : GrowthRules.all()) assertTrue(r.line().equals(GrowthRules.GENERAL) || GrowthRules.LINES.contains(r.line()), r.line());
    }

    @Test
    void aLineFollowsTheGeneralRulesAndItsOwn() {
        List<GrowthRule> goblin = GrowthRules.forLine("goblin");
        assertTrue(goblin.contains(find("goblin", "strength")));
        assertTrue(goblin.contains(find(GrowthRules.GENERAL, "strength")));
        assertFalse(goblin.contains(find("orc", "steel_strength")));
        assertTrue(GrowthRules.forLine(null).stream().allMatch(r -> r.line().equals(GrowthRules.GENERAL)));
    }

    @Test
    void ourOwnLinesHaveRulesAndARaceToStartFrom() {
        for (String line : List.of("kobold", "insectar", "elemental", "pixie", "dryad")) {
            assertTrue(GrowthRules.LINES.contains(line), line);
            assertTrue(GrowthRules.all().stream().anyMatch(r -> r.line().equals(line)), line);
        }
        assertEquals("insectar", GrowthRules.lineFrom("tensura_anotherworld:wasp_insectar").orElseThrow());
        assertTrue(GrowthRules.lineFrom("tensura:goblin").isEmpty());
    }

    @Test
    void theLeastCompleteNeedIsTheProgress() {
        GrowthRule strength = find(GrowthRules.GENERAL, "strength");
        Map<Stat, Double> have = Map.of(Stat.EP, 4_000.0, Stat.KILLS, 25.0);
        assertEquals(0.25, strength.fraction(s -> have.getOrDefault(s, 0.0), s -> strength.needs().get(s)), 1e-9);
        assertFalse(strength.met(s -> have.getOrDefault(s, 0.0), s -> strength.needs().get(s), true, true));
        Map<Stat, Double> enough = Map.of(Stat.EP, 5_000.0, Stat.KILLS, 100.0);
        assertTrue(strength.met(s -> enough.getOrDefault(s, 0.0), s -> strength.needs().get(s), false, false), "no gates on it");
    }

    @Test
    void gatesHoldBackAMetRule() {
        GrowthRule shadow = find("goblin", "shadow_motion");
        assertEquals("tensura:hobgoblin", shadow.race());
        assertFalse(shadow.met(s -> 1_000, s -> shadow.needs().get(s), false, true));
        assertTrue(shadow.met(s -> 1_000, s -> shadow.needs().get(s), true, true));
        GrowthRule bodyDouble = find("ogre", "body_double");
        assertTrue(bodyDouble.needs().isEmpty());
        assertFalse(bodyDouble.met(s -> 0, s -> 0, true, false));
        assertTrue(bodyDouble.met(s -> 0, s -> 0, true, true));
    }

    @Test
    void presetsMatchByNameThenNumber() {
        List<String> names = List.of("Preset 1", "Defend", "Hunt");
        assertEquals(2, Presets.matching("hunt", 0, names));
        assertEquals(1, Presets.matching("Preset 9", 1, names));
        assertEquals(-1, Presets.matching("Raid", 5, names));
    }
}
