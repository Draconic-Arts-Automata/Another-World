package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WildKindTest {
    @Test
    void aNamedOneGrowsAlongItsOwnLine() {
        assertEquals("high_kobold", WildKind.KOBOLD.at("kobold", 1));
        assertEquals("greater_wasp_insectar", WildKind.INSECTAR.at("wasp_insectar", 1));
        assertEquals("fairy_queen", WildKind.PIXIE.at("fairy_noble", 2));
        assertEquals("fairy_queen", WildKind.PIXIE.at("fairy_noble", 9), "no further than its last");
        assertEquals(1, WildKind.INSECTAR.stage("greater_ant_insectar"));
    }

    @Test
    void everyStageHasABodyToShow() {
        for (WildKind kind : List.of(WildKind.KOBOLD, WildKind.PIXIE, WildKind.DRYAD, WildKind.INSECTAR)) {
            for (List<String> line : kind.lines()) assertEquals(kind.lastStage(), line.size() - 1, line.toString());
            for (String body : kind.bodies())
                assertTrue(Files.exists(Path.of("src/main/resources/assets/tensura_anotherworld/geometry/" + body + ".json")), body);
        }
    }
}
