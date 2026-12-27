package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

/** An element trial's waves: how many lesser, medium and greater elementals come in each. */
public record TrialWaves(int lesser, int medium, int greater) {
    /** How many waves a trial has. */
    public static final int WAVES = 3;

    /** Wave 1 to {@link #WAVES}; each player beyond the first brings a few more. */
    public static TrialWaves of(int wave, int players) {
        int more = Math.max(0, players - 1);
        return switch (wave) {
            case 1 -> new TrialWaves(4 + 2 * more, 0, 0);
            case 2 -> new TrialWaves(2 + more, 3 + more, 0);
            default -> new TrialWaves(0, 3 + more, 1 + more / 2);
        };
    }

    public int count() {
        return lesser + medium + greater;
    }

    /** The stage of the {@code i}th of them: the strongest first. */
    public int stage(int i) {
        return i < greater ? 3 : i < greater + medium ? 2 : 1;
    }
}
