package nz.co.draconicartsautomata.tensura_anotherworld.people;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * SlimePack's people settings ({@code serverconfig/tensura_anotherworld-people-server.toml}); the framework's own
 * (life stages, family, villagers) are in {@code nations-people-server.toml}.
 */
public final class PeopleConfig {
    /** Lang key prefix of every option (MezzConfig GUI, Configured and NeoForge's own screen read it). */
    private static final String K = "tensura_anotherworld.configuration.";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue OTHERWORLDER_DAYS, OTHERWORLDER_TALENT;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Family: the people's children.").translation(K + "family").push("family");
        OTHERWORLDER_DAYS = b.comment("Days an otherworlder child's unstable magicules take to kill it, unless a spirit comes to dwell in it.")
                .translation(K + "family.otherworlder_days").defineInRange("otherworlder_days", 30, 1, 1000);
        OTHERWORLDER_TALENT = b.comment("How much a grown otherworlder's working skill rises (of 50) that goes with the unique skill they woke to.")
                .translation(K + "family.otherworlder_talent").defineInRange("otherworlder_talent", 15, 0, 50);
        b.pop();
        SPEC = b.build();
    }

    private PeopleConfig() {
    }
}
