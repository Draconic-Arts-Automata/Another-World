package nz.co.draconicartsautomata.tensura_anotherworld.races;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The lords and dragons against a player of the strength they are meant for, in good gear and by the weapon alone. Armour as the pack's
 * Apothic Attributes counts it: a / (a + armour) of a blow is left, a being 10, or 10 and half of what the blow has over 20; each
 * point of protection takes 2.5%.
 */
class BossStrengthTest {
    private static double left(double blow, double armour, double protection) {
        double a = blow < 20 ? 10 : 10 + (blow - 20) / 2;
        return blow * a / (a + armour) * (1 - Math.min(0.85, protection * 0.025));
    }

    private static void between(String what, double least, double is, double most) {
        assertTrue(is >= least && is <= most, what + ": " + is);
    }

    /** A saint of 400,000 EP: 500 health, high magisteel with protection IV, a blow of 25 twice a second. */
    @Test
    void anElementalLordIsAFight() {
        between("share of a player's health a blow takes", 0.1, left(RacesConfig.LORD_ATTACK.getDefault(), 24, 16) / 500, 0.18);
        between("seconds it stands", 45, RacesConfig.LORD_HEALTH.getDefault() / (left(25, 12, 0) * 2), 120);
    }

    /** A saint of a million EP: 500 health, adamantite with protection IV, a blow of 55 twice a second. */
    @Test
    void aTrueDragonIsAGreaterOne() {
        between("share of a player's health a bite takes", 0.06, left(RacesConfig.DRAGON_ATTACK.getDefault(), 48, 16) / 500, 0.12);
        between("seconds it stands", 40, RacesConfig.DRAGON_HEALTH.getDefault() / (left(55, 20, 0) * 2), 180);
    }
}
