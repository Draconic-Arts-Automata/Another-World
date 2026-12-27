package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

/** Whether a lord altar's lord still is: what the altar can see of it, look by look. */
public final class LordWatch {
    /** Looks in a row at a loaded place without the lord before it counts as gone. */
    public static final int MISSES = 3;

    public enum Verdict { ABOUT, AWAY, GONE }

    private int misses;

    /**
     * One look. {@code alive}: it is loaded and lives; {@code fallen}: it is known to have died or been removed;
     * {@code placeLoaded}: the place it was last seen at, and its creatures, are loaded.
     */
    public Verdict look(boolean alive, boolean fallen, boolean placeLoaded) {
        if (!alive && !fallen && placeLoaded && ++misses < MISSES) return Verdict.AWAY;
        boolean gone = !alive && (fallen || placeLoaded);
        misses = 0;
        return alive ? Verdict.ABOUT : gone ? Verdict.GONE : Verdict.AWAY;
    }
}
