package nz.co.draconicartsautomata.tensura_anotherworld.rebirth;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server (per-world) settings: {@code <world>/serverconfig/tensura_anotherworld-rebirth-server.toml}. */
public final class RebirthConfig {
    /** Lang key prefix of every option (MezzConfig GUI, Configured and NeoForge's own screen read it). */
    private static final String K = "tensura_anotherworld.configuration.";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue KEEP_COST;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("What reincarnating costs.").translation(K + "rebirth").push("rebirth");
        KEEP_COST = b.comment("Share of the EP held that each skill kept through a rebirth takes (0.1 = 10 %; 0 = keeping is free).",
                        "What is left must still reach the EP the next grade asks for.")
                .translation(K + "rebirth.keep_cost").defineInRange("keep_cost", 0.1, 0, 0.9);
        b.pop();
        SPEC = b.build();
    }

    private RebirthConfig() {
    }
}
