package nz.co.draconicartsautomata.tensura_anotherworld.magicules;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** Server (per-world) settings: {@code <world>/serverconfig/magicules-server.toml}. */
public final class MagiculesConfig {
    /** Lang key prefix of every option (MezzConfig GUI, Configured and NeoForge's own screen read it). */
    private static final String K = "tensura_anotherworld.configuration.";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue UPDATE_INTERVAL;
    public static final ModConfigSpec.DoubleValue MIN_EP;
    public static final ModConfigSpec.DoubleValue SCALE;
    public static final ModConfigSpec.DoubleValue EXPONENT;
    public static final ModConfigSpec.DoubleValue GROWTH;
    public static final ModConfigSpec.DoubleValue DECAY;
    public static final ModConfigSpec.DoubleValue BLOCK_SHARE, CHUNK_SHARE;
    public static final ModConfigSpec.IntValue STEEPED_SECONDS;
    public static final ModConfigSpec.DoubleValue REFERENCE_DENSITY;

    public static final ModConfigSpec.BooleanValue MONSTERS_CHANGE, HUMANS_SUFFER;
    public static final ModConfigSpec.DoubleValue MONSTER_DENSITY, HUMAN_DENSITY;
    public static final ModConfigSpec.IntValue ELITE_MINUTES, CHAMPION_MINUTES, EVOLVE_MINUTES, HUMAN_GRACE;

    public static final ModConfigSpec.BooleanValue BIRTHS;
    public static final ModConfigSpec.DoubleValue BIRTH_DENSITY;
    public static final ModConfigSpec.IntValue CROWD_RADIUS, CROWD_DAY, CROWD_NIGHT, GRAVE_RADIUS, GRAVE_MINUTES;
    public static final ModConfigSpec.IntValue BORN_PER_PLAYER, BORN_IN_ALL, BORN_AT_ONCE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> NO_BIRTHS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Emanation: how creatures saturate the chunk they stand in with magicules.").translation(K + "emanation").push("emanation");
        UPDATE_INTERVAL = b.comment("Ticks between saturation updates.")
                .translation(K + "emanation.update_interval").defineInRange("update_interval", 200, 20, 6000);
        MIN_EP = b.comment("Creatures below this EP don't saturate their chunk.")
                .translation(K + "emanation.min_ep").defineInRange("min_ep", 1_000.0, 0, Double.MAX_VALUE);
        SCALE = b.comment("Target offset = scale * (summed EP in the chunk) ^ exponent.")
                .translation(K + "emanation.scale").defineInRange("scale", 50.0, 0, Double.MAX_VALUE);
        EXPONENT = b.comment("The exponent of that formula (1 = in step with the EP, lower = each creature adds less).")
                .translation(K + "emanation.exponent").defineInRange("exponent", 0.5, 0.1, 1.0);
        GROWTH = b.comment("Share of the gap to the target closed per update while rising.")
                .translation(K + "emanation.growth").defineInRange("growth", 0.02, 0.0001, 1.0);
        DECAY = b.comment("Share of the gap closed per update while falling (the creature left).")
                .translation(K + "emanation.decay").defineInRange("decay", 0.005, 0.0001, 1.0);
        b.pop();
        b.comment("Conversion: blocks turning into others where magicules are dense.").translation(K + "conversion").push("conversion");
        BLOCK_SHARE = b.comment("Share of its chunk's magicules one block absorbs a second.")
                .translation(K + "conversion.block_share").defineInRange("block_share", 0.005, 0, 1.0);
        CHUNK_SHARE = b.comment("Share all blocks of a chunk absorb a second together; more blocks than that feeds slow each other down.")
                .translation(K + "conversion.chunk_share").defineInRange("chunk_share", 0.05, 0, 1.0);
        STEEPED_SECONDS = b.comment("Newly generated land: its metals have already absorbed up to this many seconds' worth.")
                .translation(K + "conversion.steeped_seconds").defineInRange("steeped_seconds", 600, 0, 1_000_000);
        REFERENCE_DENSITY = b.comment("Magicule density at which an infuser runs at the recipe's listed speed.")
                .translation(K + "conversion.reference_density").defineInRange("reference_density", 5_000.0, 1, Double.MAX_VALUE);
        b.pop();
        b.comment("Exposure: what living in dense magicules does to creatures.").translation(K + "exposure").push("exposure");
        MONSTERS_CHANGE = b.comment("Whether wild monsters become elites and champions where magicules are dense.")
                .translation(K + "exposure.monsters_change").define("monsters_change", true);
        MONSTER_DENSITY = b.comment("The least density at which they do; denser places change them faster, up to four times.")
                .translation(K + "exposure.monster_density").defineInRange("monster_density", 15_000.0, 1, Double.MAX_VALUE);
        ELITE_MINUTES = b.comment("Minutes at that density until a common monster is an elite.")
                .translation(K + "exposure.elite_minutes").defineInRange("elite_minutes", 30, 1, 100_000);
        CHAMPION_MINUTES = b.comment("Minutes more until the elite is a champion.")
                .translation(K + "exposure.champion_minutes").defineInRange("champion_minutes", 60, 1, 100_000);
        EVOLVE_MINUTES = b.comment("Minutes at that density until a creature whose kind has a next form (data: magicules/evolution) turns into it.")
                .translation(K + "exposure.evolve_minutes").defineInRange("evolve_minutes", 60, 1, 100_000);
        HUMANS_SUFFER = b.comment("Whether players of a human line sicken where magicules are too dense for them.")
                .translation(K + "exposure.humans_suffer").define("humans_suffer", true);
        HUMAN_DENSITY = b.comment("The density any human can bear; their own EP is added to it.")
                .translation(K + "exposure.human_density").defineInRange("human_density", 40_000.0, 0, Double.MAX_VALUE);
        HUMAN_GRACE = b.comment("Seconds a human can stay before magicule poisoning sets in.")
                .translation(K + "exposure.human_grace").defineInRange("human_grace", 60, 1, 3600);
        b.pop();
        b.comment("Births: dense magicules gather into low monsters (data: magicules/birth).").translation(K + "births").push("births");
        BIRTHS = b.comment("Whether they do.").translation(K + "births.enabled").define("enabled", true);
        // (it was "density", 15,000: less than the 20,000 an Ancient Forest always holds, where most worlds begin)
        BIRTH_DENSITY = b.comment("The least density. An Ancient Forest holds 20,000 by itself. What players themselves add to a place doesn't count.")
                .translation(K + "births.density").defineInRange("least_density", 30_000.0, 1, Double.MAX_VALUE);
        BORN_PER_PLAYER = b.comment("The most born monsters around a player, reached at three times that density; a third of it at the least density.")
                .translation(K + "births.per_player").defineInRange("per_player", 30, 0, 200);
        BORN_IN_ALL = b.comment("The most born monsters in a dimension.")
                .translation(K + "births.in_all").defineInRange("in_all", 120, 0, 1000);
        BORN_AT_ONCE = b.comment("The most that form around a player with one saturation update.")
                .translation(K + "births.at_once").defineInRange("at_once", 4, 1, 50);
        NO_BIRTHS = b.comment("Dimensions where nothing forms: those with monsters of their own making.")
                .translation(K + "births.not_in").defineListAllowEmpty("not_in", List.of("tensura:hell", "tensura:labyrinth", "tensura:boss_area", "tensura_anotherworld:labyrinth"),
                        () -> "minecraft:the_nether", o -> o instanceof String);
        b.pop();
        b.comment("Crowds: wild monsters don't stand in one heap in the open, and leave the place where a player died.").translation(K + "crowds").push("crowds");
        CROWD_RADIUS = b.comment("Blocks around a place in the open that are looked at before another monster comes there by itself.")
                .translation(K + "crowds.radius").defineInRange("radius", 32, 1, 128);
        CROWD_DAY = b.comment("The most monsters there by day.")
                .translation(K + "crowds.by_day").defineInRange("by_day", 3, 0, 1000);
        CROWD_NIGHT = b.comment("The most monsters there by night.")
                .translation(K + "crowds.by_night").defineInRange("by_night", 6, 0, 1000);
        GRAVE_RADIUS = b.comment("Blocks around a player's death from which wild monsters leave, and where none come.")
                .translation(K + "crowds.grave_radius").defineInRange("grave_radius", 48, 1, 128);
        GRAVE_MINUTES = b.comment("Minutes none come there; 0: they neither leave nor stay away.")
                .translation(K + "crowds.grave_minutes").defineInRange("grave_minutes", 5, 0, 1000);
        b.pop();
        SPEC = b.build();
    }

    private MagiculesConfig() {
    }
}
