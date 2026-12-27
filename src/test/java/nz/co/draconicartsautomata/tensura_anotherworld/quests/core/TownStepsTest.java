package nz.co.draconicartsautomata.tensura_anotherworld.quests.core;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TownStepsTest {
    private static TownSteps.Town town(int citizens, Set<String> jobs, Set<String> zones, Set<String> gives, Set<String> stances) {
        return new TownSteps.Town(citizens, jobs, zones, gives, 0, false, 0, false, false, false, stances, false, false);
    }

    @Test
    void aNewNationIsOnlyFounded() {
        assertEquals(Set.of("founded"), TownSteps.reached(town(0, Set.of("resident"), Set.of(), Set.of(), Set.of("neutral"))));
    }

    @Test
    void aFarmNeedsAFarmerItsFieldAndAStore() {
        assertFalse(TownSteps.reached(town(1, Set.of("farmer"), Set.of("farm"), Set.of(), Set.of())).contains("farm"));
        assertTrue(TownSteps.reached(town(1, Set.of("farmer"), Set.of("farm", "storage"), Set.of(), Set.of())).contains("farm"));
    }

    @Test
    void buildingsCountByWhatTheyGive() {
        Set<String> steps = TownSteps.reached(town(45, Set.of(), Set.of(), Set.of("any", "inn", "food", "job:teacher", "school"), Set.of()));
        assertTrue(steps.containsAll(Set.of("built", "tavern", "school", "citizens_10", "citizens_40")));
        assertFalse(steps.contains("citizens_100"));
        assertFalse(steps.contains("clinic"));
        // a gate on the wall isn't a building of the town
        assertFalse(TownSteps.reached(town(1, Set.of(), Set.of(), Set.of("wall_feature"), Set.of())).contains("built"));
    }

    @Test
    void anAllianceIsAlsoPeaceAndAVassalAVictory() {
        assertTrue(TownSteps.reached(town(1, Set.of(), Set.of(), Set.of(), Set.of("alliance"))).containsAll(Set.of("peace", "alliance")));
        Set<String> won = TownSteps.reached(town(1, Set.of(), Set.of(), Set.of(), Set.of("vassal")));
        assertTrue(won.contains("victory"));
        assertFalse(won.contains("peace"));
    }

    @Test
    void everyStepHasItsAdvancement() {
        for (String step : TownSteps.all()) {
            assertTrue(Files.exists(Path.of("src/main/resources/data/tensura_anotherworld/advancement/nation", step + ".json")), step);
        }
    }
}
