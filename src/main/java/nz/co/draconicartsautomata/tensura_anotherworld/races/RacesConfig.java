package nz.co.draconicartsautomata.tensura_anotherworld.races;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings ({@code config/races-common.toml}). */
public final class RacesConfig {
    /** Lang key prefix of every option (MezzConfig GUI, Configured and NeoForge's own screen read it). */
    private static final String K = "tensura_anotherworld.configuration.";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue ELITE_CHANCE, CHAMPION_CHANCE, CONTRACT_AT, CONTRACT_MAGICULE, CARAVAN_SPEED, LORD_HEALTH, LORD_ATTACK, LORD_CROWD, DRAGON_HEALTH, DRAGON_ATTACK;
    public static final ModConfigSpec.BooleanValue REGIONAL_LOOKS;
    public static final ModConfigSpec.IntValue CARAVANS, CARAVAN_RANGE, CARAVAN_REST, CORE_REST, MAX_CONTRACTS, CONTRACT_WAIT, LORD_BIG_MOVE, LORD_REST, DRAGON_RETURN_DAYS,
            DRAGON_CALL_DAYS, DRAGON_CALL_SECONDS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Variants of Tensura's creatures.").translation(K + "variants").push("variants");
        ELITE_CHANCE = b.comment("Chance a Tensura creature appears as an elite (more EP and health, a skill, a title).")
                .translation(K + "variants.elite_chance").defineInRange("elite_chance", 0.06, 0, 1);
        CHAMPION_CHANCE = b.comment("Chance it appears as a champion (much stronger, two or three skills).")
                .translation(K + "variants.champion_chance").defineInRange("champion_chance", 0.01, 0, 1);
        REGIONAL_LOOKS = b.comment("Creatures take a regional look from the land they come from (desert, frost, jungle, bog, nether, deep, mushroom).")
                .translation(K + "variants.regional_looks").define("regional_looks", true);
        b.pop();
        b.comment("Elemental lords and what they leave.").translation(K + "lords").push("lords");
        CORE_REST = b.comment("Seconds a core of light or darkness rests after it was used.")
                .translation(K + "lords.core_rest").defineInRange("core_rest", 60, 0, 3600);
        MAX_CONTRACTS = b.comment("How many elemental lords one player may hold a contract with.")
                .translation(K + "lords.max_contracts").defineInRange("max_contracts", 2, 0, 7);
        CONTRACT_AT = b.comment("Share of its health at which a lord offers a contract to a worthy player.")
                .translation(K + "lords.contract_at").defineInRange("contract_at", 0.25, 0.01, 1);
        CONTRACT_WAIT = b.comment("Seconds a lord waits for an answer to its offer.")
                .translation(K + "lords.contract_wait").defineInRange("contract_wait", 60, 5, 3600);
        CONTRACT_MAGICULE = b.comment("Share of a player's base maximum magicules each contract adds.")
                .translation(K + "lords.contract_magicule").defineInRange("contract_magicule", 0.1, 0, 10);
        LORD_HEALTH = b.comment("Health of an elemental lord.")
                .translation(K + "lords.health").defineInRange("health", 1500.0, 20, 1_000_000);
        LORD_ATTACK = b.comment("What a lord's plain blow does, before armour; its other attacks are shares of it.")
                .translation(K + "lords.attack").defineInRange("attack", 160.0, 1, 10_000);
        LORD_CROWD = b.comment("Share of its health a lord gains for each further player near.")
                .translation(K + "lords.crowd_health").defineInRange("crowd_health", 0.6, 0, 10);
        LORD_BIG_MOVE = b.comment("Seconds between a lord's big moves, in the last third of its health.")
                .translation(K + "lords.big_move").defineInRange("big_move", 30, 10, 600);
        LORD_REST = b.comment("Seconds a lord rests after its big move.")
                .translation(K + "lords.rest").defineInRange("rest", 6, 0, 60);
        b.pop();
        b.comment("True Dragons. Their health for each further player, time between big moves and rest after one are the lords'.").translation(K + "dragons").push("dragons");
        DRAGON_HEALTH = b.comment("Health of a True Dragon. Above the most health the game allows a creature, blows are weakened to match.")
                .translation(K + "dragons.health").defineInRange("health", 3000.0, 100, 1_000_000);
        DRAGON_ATTACK = b.comment("What a dragon's bite does, before armour; its other attacks are shares of it. One that answers a friend's call strikes as before, with 30.")
                .translation(K + "dragons.attack").defineInRange("attack", 120.0, 1, 10_000);
        DRAGON_RETURN_DAYS = b.comment("Days a beaten dragon stays an egg.")
                .translation(K + "dragons.return_days").defineInRange("return_days", 7, 1, 1000);
        DRAGON_CALL_DAYS = b.comment("Days before a dragon answers the same friend again.")
                .translation(K + "dragons.call_days").defineInRange("call_days", 7, 0, 1000);
        DRAGON_CALL_SECONDS = b.comment("Seconds a called dragon stays.")
                .translation(K + "dragons.call_seconds").defineInRange("call_seconds", 60, 5, 600);
        b.pop();
        b.comment("Kobold caravans that travel between the overworld's settlements.").translation(K + "caravans").push("caravans");
        CARAVANS = b.comment("Most caravans on the road at once (one for every three known settlements); 0 for none.")
                .translation(K + "caravans.most").defineInRange("most", 6, 0, 64);
        CARAVAN_RANGE = b.comment("How far apart two settlements on their way may be, in blocks.")
                .translation(K + "caravans.range").defineInRange("range", 3000, 128, 100_000);
        CARAVAN_SPEED = b.comment("Blocks a second they go while no player is near.")
                .translation(K + "caravans.speed").defineInRange("speed", 1.5, 0.1, 20);
        CARAVAN_REST = b.comment("Minutes they rest at a settlement.")
                .translation(K + "caravans.rest").defineInRange("rest", 10, 0, 1000);
        b.pop();
        SPEC = b.build();
    }

    private RacesConfig() {
    }
}
