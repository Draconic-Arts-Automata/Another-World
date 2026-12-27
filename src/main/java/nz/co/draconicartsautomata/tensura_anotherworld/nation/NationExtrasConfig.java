package nz.co.draconicartsautomata.tensura_anotherworld.nation;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** Settings of what this mod adds to nations ({@code config/tensura_anotherworld-nation-common.toml}). */
public final class NationExtrasConfig {
    /** Lang key prefix of every option (MezzConfig GUI, Configured and NeoForge's own screen read it). */
    private static final String K = "tensura_anotherworld.configuration.";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue CROWN_RANGE, CROWN_STRENGTH, CROWN_RESISTANCE, JOIN_EP, JOIN_GIFTS, JOIN_CONTRIBUTION, REVIVAL_MAGICULES, GUILD_POSTINGS, GUILD_AT_ONCE, GUILD_BY_CITIZENS;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> GUILD_RANKS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("The Crown of Nations.").translation(K + "crown").push("crown");
        CROWN_RANGE = b.comment("Blocks around its wearer in which the wearer's own subordinates and citizens fight harder (0: none).")
                .translation(K + "crown.range").defineInRange("range", 32, 0, 128);
        CROWN_STRENGTH = b.comment("Level of Strength it gives them (0: none).").translation(K + "crown.strength").defineInRange("strength", 1, 0, 10);
        CROWN_RESISTANCE = b.comment("Level of Resistance it gives them (0: none).").translation(K + "crown.resistance").defineInRange("resistance", 1, 0, 4);
        b.pop();
        b.comment("Joining a rival nation.").translation(K + "join").push("join");
        JOIN_EP = b.comment("Max EP the peoples that respect strength ask of someone who wants to join them.")
                .translation(K + "join.strength").defineInRange("strength", 5000, 0, 100_000_000);
        JOIN_GIFTS = b.comment("Bundles of goods a member may bring their nation in a day.")
                .translation(K + "join.gifts_per_day").defineInRange("gifts_per_day", 3, 0, 100);
        JOIN_CONTRIBUTION = b.comment("Contribution a member earns for each bundle.")
                .translation(K + "join.gift_contribution").defineInRange("gift_contribution", 5, 0, 1000);
        b.pop();
        b.comment("Bringing back a nation's dead.").translation(K + "revival").push("revival");
        REVIVAL_MAGICULES = b.comment("Magicules the leader gives for someone of up to 1,000 EP; more for someone stronger, as the crystals.")
                .translation(K + "revival.magicules").defineInRange("magicules", 1000, 0, 100_000_000);
        b.pop();
        b.comment("The adventurers' guild.").translation(K + "guild").push("guild");
        GUILD_POSTINGS = b.comment("Tasks on a guild's board, new ones each day.").translation(K + "guild.postings").defineInRange("postings", 6, 1, 24);
        GUILD_AT_ONCE = b.comment("Tasks a player may have at once.").translation(K + "guild.at_once").defineInRange("at_once", 3, 1, 10);
        GUILD_BY_CITIZENS = b.comment("Tasks of a day the nation's own people may take (0: they leave them all).")
                .translation(K + "guild.by_citizens").defineInRange("by_citizens", 3, 0, 24);
        GUILD_RANKS = b.comment("Tasks done to reach rank E, D, C, B and A.").translation(K + "guild.ranks")
                .defineList("ranks", List.of(5, 15, 40, 100, 250), () -> 1, n -> n instanceof Integer i && i > 0);
        b.pop();
        SPEC = b.build();
    }

    private NationExtrasConfig() {
    }
}
