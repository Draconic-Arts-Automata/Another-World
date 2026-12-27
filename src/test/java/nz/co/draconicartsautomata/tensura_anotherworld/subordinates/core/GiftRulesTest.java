package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GiftRules.Kind;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GiftRules.Refusal;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GiftRulesTest {
    private static Refusal ask(boolean named, int given, Kind kind, boolean giver, double ep, int weighing, double magicules) {
        return GiftRules.refusal(named, false, false, given, giver ? 5 : 3, kind, giver, ep, 1000, weighing, 5, magicules, 2000);
    }

    @Test
    void aGiftCostsItsUseManyTimesOverButNeverNothing() {
        assertEquals(4000, GiftRules.cost(200, 20, 1000));
        assertEquals(1000, GiftRules.cost(0, 20, 1000));
    }

    @Test
    void eachGiftWeighsUntilItsDayIsOver() {
        List<Long> still = GiftRules.weighing(List.of(100L, 200L, 300L), 200);
        assertEquals(List.of(300L), still);
        assertEquals(0.7, GiftRules.left(3, 0.1), 1e-9);
        assertEquals(1, GiftRules.left(0, 0.1), 1e-9);
        assertEquals(0.1, GiftRules.left(9, 0.5), 1e-9);
    }

    @Test
    void whatStandsInTheWay() {
        assertNull(ask(true, 0, Kind.EXTRA, false, 1000, 0, 2000));
        assertEquals(Refusal.UNNAMED, ask(false, 0, Kind.COMMON, false, 1e6, 0, 1e6));
        assertEquals(Refusal.FULL, ask(true, 3, Kind.COMMON, false, 1e6, 0, 1e6));
        assertNull(ask(true, 4, Kind.UNIQUE, true, 1e6, 0, 1e6));
        assertEquals(Refusal.NEEDS_GIVER, ask(true, 0, Kind.UNIQUE, false, 1e6, 0, 1e6));
        assertEquals(Refusal.TOO_WEAK, ask(true, 0, Kind.COMMON, false, 999, 0, 1e6));
        assertEquals(Refusal.SPENT, ask(true, 0, Kind.COMMON, false, 1e6, 5, 1e6));
        assertEquals(Refusal.TOO_DEAR, ask(true, 0, Kind.COMMON, false, 1e6, 0, 1999));
    }
}
