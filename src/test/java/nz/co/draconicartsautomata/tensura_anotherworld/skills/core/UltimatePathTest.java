package nz.co.draconicartsautomata.tensura_anotherworld.skills.core;

import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.UltimatePath.Kind;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.UltimatePath.Need;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UltimatePathTest {
    private static final Component X = Component.empty();

    private static UltimatePath path(String id, Need... needs) {
        return new UltimatePath(id, X, X, List.of(needs), List.of());
    }

    private static Need own(boolean met) {
        return Need.yes(Kind.OWN, X, met);
    }

    private static final Need MOMENT = Need.yes(Kind.MOMENT, X, false);

    @Test
    void whatTheHolderHasTowardItPutsItWithinReach() {
        assertTrue(path("raphael", own(true), MOMENT).near());
        assertFalse(path("raphael", own(false), MOMENT).near());
        assertFalse(path("indra", own(false), new Need(Kind.EP, X, 2_000_000, 1_000_000)).near(), "strength alone leads nowhere");
        assertTrue(path("surya", new Need(Kind.OWN, X, 0.01, 100)).near(), "held, not yet mastered");
        assertFalse(new Need(Kind.OWN, X, 99, 100).met());
    }

    @Test
    void theNearestComeFirstAndTheRestKeepTheirOrder() {
        List<UltimatePath> sorted = UltimatePath.sorted(List.of(
                path("far", own(false), MOMENT),
                path("half", own(true), own(false), MOMENT),
                path("far_too", own(false)),
                path("next", own(true), MOMENT)));
        assertEquals(List.of("next", "half", "far", "far_too"), sorted.stream().map(UltimatePath::id).toList());
    }

    @Test
    void anUltimateWithTwoWaysIsOneLineWithTheOtherWayInItsNotes() {
        List<UltimatePath> one = UltimatePath.oneEach(List.of(path("satanael", own(true)), path("lucifer", own(false)), path("satanael", own(false))),
                p -> Component.literal("or " + p.needs().size()));
        assertEquals(List.of("satanael", "lucifer"), one.stream().map(UltimatePath::id).toList());
        assertTrue(one.getFirst().needs().getFirst().met(), "the nearer way is the one shown");
        assertEquals("or 1", one.getFirst().notes().getFirst().getString());
        assertTrue(one.get(1).notes().isEmpty());
    }

    @Test
    void everyRaceAnUltimateAsksForHasAName() throws IOException {
        String unlocks = Files.readString(Path.of("src/main/java/nz/co/draconicartsautomata/tensura_anotherworld/skills/ultimate/Unlocks.java"));
        String lang = Files.readString(Path.of("src/main/resources/assets/tensura_anotherworld/lang/en_us.json"));
        List<String> tags = Pattern.compile("raceTag\\(\"[a-z_]+:([a-z_/]+)\"\\)").matcher(unlocks).results().map(m -> m.group(1)).distinct().toList();
        assertFalse(tags.isEmpty());
        for (String tag : tags) assertTrue(lang.contains("\"screen.tensura_anotherworld.paths.race." + tag + "\""), tag);
    }
}
