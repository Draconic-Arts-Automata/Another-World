package nz.co.draconicartsautomata.tensura_anotherworld.summons;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings of people who summon, and of the calls that reach players. */
public final class SummonsConfig {
    private static final String K = "tensura_anotherworld.configuration.summons.";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue GIFTED;
    public static final ModConfigSpec.DoubleValue MASTERS;
    public static final ModConfigSpec.IntValue REST;
    public static final ModConfigSpec.IntValue STAYS;
    public static final ModConfigSpec.DoubleValue NIGHT_CALLER;
    public static final ModConfigSpec.IntValue NIGHT_LEAST;
    public static final ModConfigSpec.IntValue NIGHT_RITE;
    public static final ModConfigSpec.DoubleValue OVERREACH;
    public static final ModConfigSpec.BooleanValue CALLS;
    public static final ModConfigSpec.IntValue FIRST_CALL;
    public static final ModConfigSpec.IntValue CALL_LEAST;
    public static final ModConfigSpec.IntValue CALL_MOST;
    public static final ModConfigSpec.IntValue CALL_STAYS;
    public static final ModConfigSpec.DoubleValue FREE;
    public static final ModConfigSpec.IntValue SERVICE;
    public static final ModConfigSpec.DoubleValue PAYMENT;

    private SummonsConfig() {
    }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("People who summon spirits and demons to fight for them.").translation(K + "people").push("people");
        GIFTED = b.comment("Share of grown people who can summon.")
            .translation(K + "people.gifted").defineInRange("gifted", 0.15, 0.0, 1.0);
        MASTERS = b.comment("Share of those who call a greater spirit or a greater daemon instead.")
            .translation(K + "people.masters").defineInRange("masters", 0.08, 0.0, 1.0);
        REST = b.comment("Seconds before the same person can summon again.")
            .translation(K + "people.rest").defineInRange("rest", 300, 10, 86400);
        STAYS = b.comment("Seconds what they summoned stays.")
            .translation(K + "people.stays").defineInRange("stays", 90, 10, 3600);
        b.pop();
        b.comment("Strangers who call a demon at night.").translation(K + "night").push("night");
        NIGHT_CALLER = b.comment("Chance each night that one does so near a player in the overworld; 0 for never.")
            .translation(K + "night.chance").defineInRange("chance", 0.15, 0.0, 1.0);
        NIGHT_LEAST = b.comment("Only near a player with at least this much EP: a lesser daemon kills a newcomer in one blow.")
            .translation(K + "night.least").defineInRange("least", 6000, 0, Integer.MAX_VALUE);
        NIGHT_RITE = b.comment("Seconds their rite takes, in which it can be broken.")
            .translation(K + "night.rite").defineInRange("rite", 40, 5, 600);
        OVERREACH = b.comment("Chance the demon is too strong for its caller, and turns on them first.")
            .translation(K + "night.overreach").defineInRange("overreach", 0.4, 0.0, 1.0);
        b.pop();
        b.comment("Calls that reach a player who is a demon in Hell or a spirit in the Spirit World.",
            "Tensura's game rule playerSummoning turns them off too.").translation(K + "calls").push("calls");
        CALLS = b.comment("Whether people call players.")
            .translation(K + "calls.on").define("on", true);
        FIRST_CALL = b.comment("Seconds in that world before the first call.")
            .translation(K + "calls.first").defineInRange("first", 90, 1, 86400);
        CALL_LEAST = b.comment("Least seconds between two calls.")
            .translation(K + "calls.least").defineInRange("least", 300, 1, 86400);
        CALL_MOST = b.comment("Most seconds between two calls.")
            .translation(K + "calls.most").defineInRange("most", 720, 1, 86400);
        CALL_STAYS = b.comment("Seconds the light of a call waits for an answer.")
            .translation(K + "calls.stays").defineInRange("stays", 60, 10, 3600);
        FREE = b.comment("Chance the caller is too weak to bind the player, who may then walk away with the body.")
            .translation(K + "calls.free").defineInRange("free", 0.25, 0.0, 1.0);
        SERVICE = b.comment("Seconds a called player has to fulfil the wish. Tensura gives 600.")
            .translation(K + "calls.service").defineInRange("service", 600, 60, 7200);
        PAYMENT = b.comment("Share of the player's most EP that a fulfilled wish adds to it (at least 300, at most 20,000).")
            .translation(K + "calls.payment").defineInRange("payment", 0.04, 0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }
}
