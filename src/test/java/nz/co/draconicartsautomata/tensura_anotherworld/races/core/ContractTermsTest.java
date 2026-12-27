package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContractTermsTest {
    @Test
    void aLordOffersOnlyToWhoItsElementAlreadyDwellsIn() {
        assertTrue(ContractTerms.worthy(0, 2, false, 3, 0), "a greater spirit");
        assertTrue(ContractTerms.worthy(1, 2, false, 0, 3), "a greater elemental");
        assertFalse(ContractTerms.worthy(0, 2, false, 2, 2), "medium is not enough");
    }

    @Test
    void neverTwiceTheSameLordNorMoreThanAllowed() {
        assertFalse(ContractTerms.worthy(1, 2, true, 4, 4));
        assertFalse(ContractTerms.worthy(2, 2, false, 4, 4));
        assertFalse(ContractTerms.worthy(0, 0, false, 4, 4), "switched off");
    }

    @Test
    void aBlowStopsAtTheOffer() {
        assertEquals(150, ContractTerms.floor(600, 0.25));
        assertEquals(1, ContractTerms.floor(20, 0.01));
    }

    @Test
    void aBlowAlreadyOnItsWayIsNoRefusal() {
        long offered = 1000, until = offered + 60 * 20;
        assertTrue(ContractTerms.stillSwinging(offered, until, 60));
        assertTrue(ContractTerms.stillSwinging(offered + 59, until, 60));
        assertFalse(ContractTerms.stillSwinging(offered + 60, until, 60), "after three seconds it is an answer");
        assertFalse(ContractTerms.stillSwinging(offered + 50, offered + 100, 5), "at most half of a short wait");
    }
}
