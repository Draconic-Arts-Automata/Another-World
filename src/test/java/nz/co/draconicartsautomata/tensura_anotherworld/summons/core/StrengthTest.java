package nz.co.draconicartsautomata.tensura_anotherworld.summons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class StrengthTest {
    @Test
    void tiersAreTensuras() {
        assertEquals(0, Strength.tier(9_999));
        assertEquals(1, Strength.tier(10_000));
        assertEquals(1, Strength.tier(139_999));
        assertEquals(2, Strength.tier(140_000));
    }

    @Test
    void aCallerHoldsOrDoesNot() {
        assertTrue(Strength.obeys(Strength.caller(8_000, 3, true), 8_000, 3));
        assertFalse(Strength.obeys(Strength.caller(8_000, 3, false), 8_000, 3));
        assertFalse(Strength.obeys(Strength.caller(8_000, 3, true), 8_000, 5));
    }

    @Test
    void paymentStaysWithinBounds() {
        assertEquals(300, Strength.payment(1_000, 0.04));
        assertEquals(4_000, Strength.payment(100_000, 0.04));
        assertEquals(20_000, Strength.payment(5_000_000, 0.04));
    }

    @Test
    void picksTheStrongestAllowed() {
        double[] eps = {1_000, 3_000, 9_000, 80_000};
        assertEquals(0, Strength.strongest(eps, 10));
        assertEquals(1, Strength.strongest(eps, 8_999));
        assertEquals(3, Strength.strongest(eps, 1e9));
    }

    @Test
    void aShareOfPeopleIsChosenAndStaysChosen() {
        Random random = new Random(5);
        int chosen = 0;
        for (int i = 0; i < 20_000; i++) {
            long id = random.nextLong();
            boolean is = Strength.chosen(id, 7, 0.15);
            assertEquals(is, Strength.chosen(id, 7, 0.15));
            chosen += is ? 1 : 0;
        }
        assertEquals(3_000, chosen, 250);
    }

    @Test
    void demonsAreNotAskedToMend() {
        assertFalse(Wish.MEND.askedOf(true));
        assertTrue(Wish.MEND.askedOf(false));
        assertTrue(Wish.DUEL.askedOf(true));
    }
}
