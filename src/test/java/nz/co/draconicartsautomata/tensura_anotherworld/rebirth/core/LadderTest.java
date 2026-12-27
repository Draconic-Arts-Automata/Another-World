package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LadderTest {
    private final Ladder ladder = new Ladder(List.of(
            new Grade(2, 200_000, Map.of("tensura:orc_lord", 1), 2, 0.05),
            new Grade(1, 50_000, Map.of(), 1, 0.05)));

    @Test
    void climbsInOrderAndAccumulatesBonuses() {
        assertEquals(1, ladder.next(0).orElseThrow().grade());
        assertEquals(2, ladder.next(1).orElseThrow().grade());
        assertTrue(ladder.next(2).isEmpty());
        assertEquals(0.10, ladder.bonus(2), 1e-9);
        assertEquals(Ladder.FIRST_LOCKS, ladder.locks(0));
        assertEquals(2, ladder.locks(2));
    }

    @Test
    void reportsWhatIsMissing() {
        Grade two = ladder.next(1).orElseThrow();
        assertEquals(2, Ladder.missing(two, 10_000, Map.of(), 0, 0.1).size());
        assertTrue(Ladder.missing(two, 200_000, Map.of("tensura:orc_lord", 1), 0, 0.1).isEmpty());
        assertEquals(1, Ladder.missing(two, 249_999, Map.of("tensura:orc_lord", 1), 2, 0.1).size(), "two kept skills take 20 %: 250,000 EP");
        assertTrue(Ladder.missing(two, 250_000, Map.of("tensura:orc_lord", 1), 2, 0.1).isEmpty());
    }

    @Test
    void eachKeptSkillTakesItsShareOfTheEpHeld() {
        Grade two = ladder.next(1).orElseThrow();
        for (int kept = 0; kept <= 4; kept++) {
            double need = two.minEp(kept, 0.1);
            assertTrue(need * (1 - 0.1 * kept) >= 200_000 - 1e-3, kept + " kept: what is left reaches the grade");
            assertTrue((need - 1) * (1 - 0.1 * kept) < 200_000, kept + " kept: no more than needed");
        }
        assertEquals(200_000, two.minEp(3, 0), "a share of 0: keeping is free");
        assertEquals(4_000_000, two.minEp(20, 0.1), "never out of reach: at most 95 % is taken");
    }
}
