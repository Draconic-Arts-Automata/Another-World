package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The races as RaceLines writes them - read as text, since its classes need the game and Tensura to load. */
class RaceLinesTest {
    private static final Map<String, String> SPECS = new LinkedHashMap<>();

    @BeforeAll
    static void read() throws IOException {
        String java = Files.readString(Path.of("src/main/java/nz/co/draconicartsautomata/tensura_anotherworld/races/race/RaceLines.java"));
        Matcher m = Pattern.compile("(?:spec|start)\\((\"tensura_anotherworld:(\\w+)\"|insectar|greater), [^;]*;").matcher(java);
        while (m.find()) SPECS.put(m.group(2) != null ? m.group(2) : m.group(1), m.group());
        assertTrue(SPECS.size() >= 18, SPECS.keySet().toString());
    }

    private static int stage(String race) {
        Matcher m = Pattern.compile("\\.element\\((\\d)\\)").matcher(SPECS.get(race));
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    @Test
    void whoeverHasAnElementGrowsInItAtEveryStage() {
        for (String line : List.of("lesser_elemental medium_elemental greater_elemental elemental_lord",
                "pixie fairy_noble fairy_queen", "dryad elder_dryad dryad_sovereign")) {
            int before = 0;
            for (String race : line.split(" ")) {
                assertTrue(stage(race) > before, race);
                before = stage(race);
            }
            assertEquals(4, before, line + ": the last holds dominion");
        }
        assertEquals(stage("medium_elemental"), stage("pixie"), "taking a vessel loses nothing");
        assertEquals(stage("medium_elemental"), stage("dryad"));
    }

    @Test
    void everyRaceOfOursHasAnAbilityOrKeepsTensuras() {
        SPECS.forEach((race, spec) -> assertTrue(spec.contains(".ability("), race));
    }
}
