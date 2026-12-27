package nz.co.draconicartsautomata.tensura_anotherworld.subordinates;

import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GiftRules;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GrowthRule;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GrowthRules;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Stat;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Server (per-world) settings: {@code <world>/serverconfig/tensura_anotherworld-subordinates-server.toml}. */
public final class SubordinatesConfig {
    /** Lang key prefix of every option (MezzConfig GUI, Configured and NeoForge's own screen read it). */
    private static final String K = "tensura_anotherworld.configuration.";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue CHECK_INTERVAL;
    public static final ModConfigSpec.IntValue NEAR;
    public static final ModConfigSpec.BooleanValue ULTIMATES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EATING_SKILLS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> FOOD_CHAIN_HOLDERS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> FOOD_CHAIN_SKILLS;
    public static final ModConfigSpec.BooleanValue USE_SKILLS;
    public static final ModConfigSpec.IntValue USE_INTERVAL;
    public static final ModConfigSpec.IntValue HOLD_TICKS;
    public static final ModConfigSpec.IntValue USE_RANGE;
    public static final ModConfigSpec.IntValue GUARD_RANGE;
    public static final ModConfigSpec.IntValue GUARD_LEASH;
    public static final ModConfigSpec.IntValue PATROL_STOPS;
    public static final ModConfigSpec.IntValue MEAL_INTERVAL;
    public static final ModConfigSpec.IntValue MEAL_NUTRITION;
    public static final ModConfigSpec.IntValue PANTRY_RANGE;
    public static final ModConfigSpec.IntValue GIFTS;
    public static final ModConfigSpec.IntValue GIFTS_WITH_GIVER;
    public static final ModConfigSpec.IntValue GIFTS_BORNE;
    public static final ModConfigSpec.DoubleValue GIFT_COST;
    public static final ModConfigSpec.DoubleValue GIFT_LEAST;
    public static final ModConfigSpec.DoubleValue GIFT_WEIGHT;
    public static final ModConfigSpec.IntValue GIFT_DAYS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> GIVERS;
    /** The EP a subordinate must have to bear a gift of each kind. */
    public static final Map<GiftRules.Kind, ModConfigSpec.DoubleValue> GIFT_EP = new EnumMap<>(GiftRules.Kind.class);
    /** Each growth rule's numbers, by stat. */
    private static final Map<GrowthRule, Map<Stat, ModConfigSpec.DoubleValue>> NEEDS = new IdentityHashMap<>();

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Growth: the skills subordinates grow into from what they do.").translation(K + "growth").push("growth");
        CHECK_INTERVAL = b.comment("Ticks between looks at whether a subordinate has grown into a skill (and Food Chain's feeding).")
                .translation(K + "growth.check_interval").defineInRange("check_interval", 20, 20, 12000);
        NEAR = b.comment("Blocks within which a subordinate counts as near its master (crafting, smelting) or an undead's death.")
                .translation(K + "growth.near").defineInRange("near", 16, 1, 128);
        ULTIMATES = b.comment("Subordinates grow into ultimate skills as players do: from one mastered, once their EP is high enough.")
                .translation(K + "growth.ultimates").define("ultimates", true);
        EATING_SKILLS = b.comment("Skills whose kills count as eating the prey (mobs eaten or absorbed).")
                .translation(K + "growth.eating_skills").defineListAllowEmpty("eating_skills", List.of("tensura:predator", "tensura:gluttony", "tensura:starved", "tensura:absorb_dissolve",
                        "tensura_anotherworld:beelzebuth", "tensura_anotherworld:azi_dahaka"), () -> "", o -> o instanceof String);
        for (String line : lines()) {
            b.comment(line.equals(GrowthRules.GENERAL) ? "Growth any subordinate can reach: the stats each skill needs."
                    : "The " + line + " line's own growth (also follows the general rules).").translation(K + "growth.line." + line).push(line);
            for (GrowthRule r : GrowthRules.all()) {
                if (!r.line().equals(line)) continue;
                b.comment("What growing into this skill takes.").translation(K + "growth.skill." + r.key()).push(r.key());
                Map<Stat, ModConfigSpec.DoubleValue> values = new EnumMap<>(Stat.class);
                r.needs().forEach((stat, amount) -> values.put(stat, b.translation(K + "growth.stat." + stat.id()).defineInRange(stat.id(), amount, 0, 1e12)));
                NEEDS.put(r, values);
                b.pop();
            }
            b.pop();
        }
        b.pop();
        b.comment("Food Chain: skills a holder of Gluttony or Starved shares down to its subordinates.").translation(K + "food_chain").push("food_chain");
        FOOD_CHAIN_HOLDERS = b.comment("Skills that hold Food Chain (Gluttony's and Starved's Receive / Provide; Beelzebuth carries Gluttony).")
                .translation(K + "food_chain.holders").defineListAllowEmpty("holders", List.of("tensura:gluttony", "tensura:starved"), () -> "", o -> o instanceof String);
        FOOD_CHAIN_SKILLS = b.comment("Skills Food Chain feeds down from the holder to its subordinates (the rest stay personal).")
                .translation(K + "food_chain.skills").defineListAllowEmpty("skills", List.of("tensura:thought_communication", "tensura:telepathy", "tensura:magic_sense",
                        "tensura:danger_sense", "tensura:self_regeneration", "tensura:strength", "tensura:water_blade",
                        "tensura:earth_manipulation", "tensura:flame_manipulation", "tensura:water_manipulation", "tensura:wind_manipulation",
                        "tensura:lightning_manipulation", "tensura:gravity_manipulation", "tensura:spatial_manipulation"), () -> "", o -> o instanceof String);
        b.pop();
        b.comment("Combat: subordinates using their skills in a fight.").translation(K + "combat").push("combat");
        USE_SKILLS = b.comment("Subordinates use the skills slotted in their active preset in a fight, on their own.")
                .translation(K + "combat.use_skills").define("use_skills", true);
        USE_INTERVAL = b.comment("Ticks between a fighting subordinate's skill uses.").translation(K + "combat.interval").defineInRange("interval", 40, 10, 1200);
        HOLD_TICKS = b.comment("Ticks a subordinate holds a skill's key before letting go (charged and held skills).")
                .translation(K + "combat.hold_ticks").defineInRange("hold_ticks", 20, 1, 400);
        USE_RANGE = b.comment("Blocks within which a subordinate uses skills on its foe.").translation(K + "combat.range").defineInRange("range", 24, 2, 128);
        b.pop();
        b.comment("Duty: subordinates standing guard or on patrol.").translation(K + "duty").push("duty");
        GUARD_RANGE = b.comment("Blocks from its post or round within which a subordinate on duty goes for monsters.")
                .translation(K + "duty.range").defineInRange("range", 16, 1, 64);
        GUARD_LEASH = b.comment("Blocks from its post or round at which it gives up a chase and walks back.")
                .translation(K + "duty.leash").defineInRange("leash", 28, 4, 128);
        PATROL_STOPS = b.comment("Stops a patrol may have at most.").translation(K + "duty.stops").defineInRange("stops", 8, 2, 32);
        b.pop();
        b.comment("Appetite: subordinates' meals.").translation(K + "appetite").push("appetite");
        MEAL_INTERVAL = b.comment("Ticks after a full meal until a subordinate is hungry again (12000 = twice a day, as citizens eat).")
                .translation(K + "appetite.interval").defineInRange("interval", 12000, 1200, 240000);
        MEAL_NUTRITION = b.comment("Food points a full meal takes (a spider eye gives 2, raw beef 3, cooked beef 8).")
                .translation(K + "appetite.meal").defineInRange("meal", 6, 1, 100);
        PANTRY_RANGE = b.comment("Blocks a hungry subordinate with nothing to eat on it goes to reach a food building (restaurant, tavern) of its master's nation.")
                .translation(K + "appetite.pantry_range").defineInRange("pantry_range", 64, 4, 512);
        b.pop();
        b.comment("Gifts: skills a master gives a subordinate.").translation(K + "gifts").push("gifts");
        GIFTS = b.comment("Skills one subordinate can be given.").translation(K + "gifts.most").defineInRange("most", 3, 0, 64);
        GIFTS_WITH_GIVER = b.comment("The same when its master holds an ultimate that can give.").translation(K + "gifts.most_with_giver").defineInRange("most_with_giver", 5, 0, 64);
        GIVERS = b.comment("Ultimates that can give: with one of them, unique skills can be given too.")
                .translation(K + "gifts.givers").defineListAllowEmpty("givers", List.of("tensura_anotherworld:shub_niggurath"), () -> "", o -> o instanceof String);
        GIFT_COST = b.comment("A gift costs this many times the magicules the skill's dearest use takes.").translation(K + "gifts.cost").defineInRange("cost", 20.0, 0, 10000);
        GIFT_LEAST = b.comment("The least magicules a gift costs.").translation(K + "gifts.least").defineInRange("least", 1000.0, 0, 1e12);
        GIFT_WEIGHT = b.comment("Share of the giver's maximum magicules each gift takes for a time.").translation(K + "gifts.weight").defineInRange("weight", 0.1, 0, 0.9);
        GIFT_DAYS = b.comment("Days (of 20 minutes) that lasts.").translation(K + "gifts.days").defineInRange("days", 1, 0, 1000);
        GIFTS_BORNE = b.comment("Gifts that can weigh on a giver at once; no more can be given until one has lifted.").translation(K + "gifts.borne").defineInRange("borne", 5, 1, 9);
        double[] ep = {1000, 10000, 100000};
        for (GiftRules.Kind kind : GiftRules.Kind.values()) {
            String id = kind.name().toLowerCase(Locale.ROOT) + "_ep";
            GIFT_EP.put(kind, b.comment("EP a subordinate needs to be given a skill of this kind.").translation(K + "gifts." + id).defineInRange(id, ep[kind.ordinal()], 0, 1e12));
        }
        b.pop();
        SPEC = b.build();
    }

    private static List<String> lines() {
        List<String> out = new ArrayList<>();
        out.add(GrowthRules.GENERAL);
        out.addAll(GrowthRules.LINES);
        return out;
    }

    /** The amount of {@code stat} rule {@code r} needs now. */
    public static double need(GrowthRule r, Stat stat) {
        ModConfigSpec.DoubleValue v = NEEDS.getOrDefault(r, Map.of()).get(stat);
        return v == null ? r.needs().getOrDefault(stat, 0.0) : v.get();
    }

    private SubordinatesConfig() {
    }
}
