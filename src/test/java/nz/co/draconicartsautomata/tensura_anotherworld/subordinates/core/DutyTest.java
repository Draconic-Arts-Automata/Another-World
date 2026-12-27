package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DutyTest {
    private static final Duty.Spot A = new Duty.Spot(0, 64, 0), B = new Duty.Spot(20, 64, 0), C = new Duty.Spot(20, 64, 20);

    @Test
    void aPatrolGoesRoundAndRound() {
        Duty d = Duty.NONE.stop(A, 8).stop(B, 8).stop(C, 8);
        assertEquals(Duty.Kind.PATROL, d.kind());
        assertEquals(A, d.spot());
        assertEquals(C, d.onward().onward().spot());
        assertEquals(A, d.onward().onward().onward().spot());
    }

    @Test
    void aFullRoundOrAKnownStopChangesNothing() {
        Duty d = Duty.NONE.stop(A, 2).stop(B, 2);
        assertSame(d, d.stop(C, 2));
        assertSame(d, d.stop(A, 8));
    }

    @Test
    void aGuardSentOnPatrolStartsAFreshRound() {
        assertEquals(1, Duty.guard(A).stop(B, 8).spots().size());
    }

    @Test
    void distanceIsToTheRoundNotItsStops() {
        Duty d = Duty.NONE.stop(A, 8).stop(B, 8);
        assertEquals(3, d.distance(10, 64, 3), 1e-9);
        assertEquals(5, Duty.guard(A).distance(3, 64, 4), 1e-9);
    }

    @Test
    void noSpotsIsNoDuty() {
        assertEquals(Duty.Kind.NONE, new Duty(Duty.Kind.GUARD, List.of(), 3).kind());
    }

    @Test
    void stancesHaveTensurasNumbers() {
        Set<Integer> seen = new HashSet<>();
        for (Command c : Command.values()) if (c.isStance()) assertTrue(seen.add(c.stance()));
        assertEquals(Set.of(0, 1, 2, 3), seen);
        assertEquals(Command.PROTECT, Command.ofStance(3));
        assertEquals(Command.NEUTRAL, Command.ofStance(9));
    }
}
