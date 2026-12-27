package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import org.junit.jupiter.api.Test;

import static nz.co.draconicartsautomata.tensura_anotherworld.races.core.LordWatch.Verdict.ABOUT;
import static nz.co.draconicartsautomata.tensura_anotherworld.races.core.LordWatch.Verdict.AWAY;
import static nz.co.draconicartsautomata.tensura_anotherworld.races.core.LordWatch.Verdict.GONE;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LordWatchTest {
    @Test
    void anUnloadedLordIsNeverGone() {
        LordWatch w = new LordWatch();
        for (int i = 0; i < 100; i++) assertEquals(AWAY, w.look(false, false, false));
        assertEquals(ABOUT, w.look(true, false, true));
    }

    @Test
    void aFallenLordIsGoneAtOnce() {
        assertEquals(GONE, new LordWatch().look(false, true, false));
    }

    @Test
    void aLordMissingFromItsLoadedPlaceIsGoneAfterAFewLooks() {
        LordWatch w = new LordWatch();
        for (int i = 1; i < LordWatch.MISSES; i++) assertEquals(AWAY, w.look(false, false, true));
        assertEquals(GONE, w.look(false, false, true));
    }

    @Test
    void onlyLooksInARowCount() {
        LordWatch w = new LordWatch();
        w.look(false, false, true);
        w.look(false, false, true);
        assertEquals(AWAY, w.look(false, false, false));
        assertEquals(AWAY, w.look(false, false, true));
        w.look(true, false, true);
        assertEquals(AWAY, w.look(false, false, true));
    }
}
