package nz.co.draconicartsautomata.tensura_anotherworld.forms.core;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShiftDefTest {
    private static final ShiftDef LORD = new ShiftDef("tensura_anotherworld:demon_lord", 500, Optional.of(ShiftDef.Requirement.TRUE_DEMON_LORD), 120);

    @Test
    void onlyTheAwakenedAreOffered() {
        assertTrue(LORD.allowed(true, false));
        assertFalse(LORD.allowed(false, true), "a true hero isn't a demon lord");
        ShiftDef hero = new ShiftDef("tensura_anotherworld:true_hero", 400, Optional.of(ShiftDef.Requirement.TRUE_HERO), 90);
        assertTrue(hero.allowed(false, true));
        assertFalse(hero.allowed(true, false), "a demon lord isn't a true hero");
        assertTrue(new ShiftDef("tensura_anotherworld:x", 0, Optional.empty(), 0).allowed(false, false));
    }

    @Test
    void blockedWhileRestingTransformedOrShort() {
        assertEquals(Optional.empty(), LORD.blocked(true, false, 500, 100, 100, false));
        assertEquals(Optional.of("message.tensura_anotherworld.shift.not_awakened"), LORD.blocked(false, false, 1e9, 100, 0, false));
        assertEquals(Optional.of("message.tensura_anotherworld.shift.resting"), LORD.blocked(true, false, 1e9, 99, 100, false));
        assertEquals(Optional.of("message.tensura_anotherworld.shift.transformed"), LORD.blocked(true, false, 1e9, 100, 0, true));
        assertEquals(Optional.of("message.tensura_anotherworld.shift.no_magicules"), LORD.blocked(true, false, 499, 100, 0, false));
    }
}
