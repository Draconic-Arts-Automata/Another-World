package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Stat.*;

/**
 * The growth table ({@code docs/design/10-skills.md}, "Subordinate skills"): Better Subordinates' set and the approved
 * additions for any race, then each race line's own (lower or unique) counts. Several rules may lead to one skill;
 * the first met gives it. Only common and extra skills - resistances are personal.
 */
public final class GrowthRules {
    /** The line of rules any race may follow. */
    public static final String GENERAL = "general";
    /** The race lines, as the table names them: Tensura's, then our own. */
    public static final List<String> LINES = List.of("goblin", "ogre", "orc", "lizardman", "merfolk", "dwarf", "elf", "harpy",
            "beastfolk", "giant", "human", "vampire", "wight", "daemon", "slime", "kobold", "insectar", "elemental", "pixie", "dryad");
    private static final String OURS = "tensura_anotherworld:";
    /** The races our own lines start from; every race that evolves from one is of its line (the nearest one counts). */
    private static final Map<String, String> ROOTS = Map.of(OURS + "kobold", "kobold", OURS + "beetle_insectar", "insectar",
            OURS + "mantis_insectar", "insectar", OURS + "wasp_insectar", "insectar", OURS + "ant_insectar", "insectar",
            OURS + "lesser_elemental", "elemental", OURS + "pixie", "pixie", OURS + "dryad", "dryad");

    private static final List<GrowthRule> RULES = new ArrayList<>();

    private static GrowthRule rule(String line, String skill) {
        GrowthRule r = new GrowthRule(line, skill);
        RULES.add(r);
        return r;
    }

    static {
        // Better Subordinates' set
        rule(GENERAL, "strength").needs(EP, 4_000).needs(KILLS, 100);
        rule(GENERAL, "water_current_control").needs(EP, 7_000);
        rule(GENERAL, "self_regeneration").needs(SLIMES_KILLED, 500);
        rule(GENERAL, "corrosion").needs(ORC_LORDS_KILLED, 1);
        rule(GENERAL, "paralysis").needs(CENTIPEDES_KILLED, 50);
        rule(GENERAL, "poison").needs(SPIDER_EYES_EATEN, 25).needs(SPIDERS_KILLED, 50);
        rule(GENERAL, "steel_strength").needs(EP, 20_000).needs(KILLS, 1_000);
        rule(GENERAL, "strengthen_body").needs(EP, 20_000).needs(DAMAGE_TAKEN, 5_000);
        rule(GENERAL, "magic_jamming").needs(CHARYBDIS, 1);
        rule(GENERAL, "ultraspeed_regeneration").needs(CHARYBDIS, 1);
        rule(GENERAL, "gravity_manipulation").needs(CHARYBDIS, 1);
        rule(GENERAL, "infinite_regeneration").needs(EP, 1_000_000).mastered("ultraspeed_regeneration");
        // the additions for any race
        rule(GENERAL, "danger_sense").needs(NEAR_DEATH, 50);
        rule(GENERAL, "magic_sense").needs(EP, 10_000).needs(MAGIC_USERS_KILLED, 100);
        rule(GENERAL, "haki").needs(EP, 30_000).needs(WEAKER_KILLS, 500);
        rule(GENERAL, "thought_acceleration").needs(EP, 50_000).needs(KILLS, 2_000);
        rule(GENERAL, "multilayer_barrier").needs(EP, 50_000).needs(PROJECTILE_DAMAGE_TAKEN, 10_000);

        rule("goblin", "strength").needs(EP, 2_000).needs(KILLS, 50);
        rule("goblin", "sense_heat_source").needs(NIGHT_KILLS, 500);
        rule("goblin", "shadow_motion").race("hobgoblin").needs(DARK_KILLS, 1_000);

        rule("ogre", "black_flame").race("kijin").needs(FIRE_KILLS, 1_000);
        rule("ogre", "sticky_steel_thread").needs(INSECTS_KILLED, 500);
        rule("ogre", "body_double").race("kijin").mastered("shadow_motion");
        rule("ogre", "analytical_appraisal").needs(CRAFTED_NEAR_MASTER, 1_000);
        rule("ogre", "thought_acceleration").needs(SWORD_KILLS, 5_000);

        rule("orc", "strengthen_body").needs(EP, 10_000).needs(DAMAGE_TAKEN, 2_500);
        rule("orc", "self_regeneration").needs(MEAT_EATEN, 500);
        rule("orc", "steel_strength").needs(EP, 10_000).needs(KILLS, 500);

        rule("lizardman", "water_blade").needs(WATER_KILLS, 200);
        rule("lizardman", "hydraulic_propulsion").needs(BLOCKS_SWUM, 5_000);
        rule("lizardman", "water_current_control").needs(BLOCKS_SWUM, 10_000);
        rule("lizardman", "water_manipulation").race("dragonewt").needs(EP, 50_000).needs(WATER_KILLS, 1_000);

        rule("merfolk", "water_blade").needs(WATER_KILLS, 100);
        rule("merfolk", "hydraulic_propulsion").needs(BLOCKS_SWUM, 2_500);
        rule("merfolk", "water_domination").race("merfolk_saint").mastered("water_manipulation");

        rule("dwarf", "analytical_appraisal").needs(ITEMS_CRAFTED, 1_000);
        rule("dwarf", "earth_manipulation").needs(BLOCKS_MINED, 10_000);
        rule("dwarf", "sense_heat_source").needs(ITEMS_SMELTED, 1_000);

        rule("elf", "magic_sense").needs(EP, 5_000);
        rule("elf", "wind_manipulation").needs(EP, 20_000).needs(BOW_KILLS, 500);
        rule("elf", "weather_manipulation").race("elf_saint").mastered("wind_manipulation");

        rule("harpy", "wind_manipulation").needs(BLOCKS_FLOWN, 20_000);
        rule("harpy", "sense_soundwave").needs(AIRBORNE_KILLS, 500);

        rule("beastfolk", "danger_sense").needs(NEAR_DEATH, 25);
        rule("beastfolk", "haki").needs(EP, 15_000).needs(WEAKER_KILLS, 250);
        rule("beastfolk", "ultra_instinct").race("beast_lord").needs(EP, 100_000).mastered("danger_sense");

        rule("giant", "strengthen_body").needs(EP, 10_000).needs(DAMAGE_TAKEN, 2_500);
        rule("giant", "steel_strength").needs(EP, 10_000).needs(KILLS, 500);
        rule("giant", "earth_manipulation").needs(BLOCKS_BROKEN, 5_000);

        rule("human", "mana_manipulation").needs(EP, 20_000).needs(SPELLS_CAST, 1_000);
        rule("human", "haki").needs(EP, 15_000).needs(KILLS, 250);
        rule("human", "thought_acceleration").needs(EP, 25_000);

        rule("vampire", "ultraspeed_regeneration").race("vampire_lord").needs(HEALTH_DRAINED, 50_000);
        rule("vampire", "mortal_fear").needs(NIGHT_KILLS, 1_000);
        rule("vampire", "magic_darkness_transform").race("vampire_lord").needs(EP, 100_000);

        rule("wight", "magic_aura").needs(EP, 20_000).needs(UNDEAD_SLAIN_NEARBY, 500);
        rule("wight", "mortal_fear").needs(KILLS, 1_000);

        rule("daemon", "magic_aura").needs(EP, 10_000);
        rule("daemon", "chant_annulment").race("greater_daemon").needs(SPELLS_CAST, 2_000);
        rule("daemon", "thought_acceleration").needs(EP, 25_000);

        rule("slime", "self_regeneration").needs(SLIMES_KILLED, 100);
        rule("slime", "water_blade").needs(WATER_KILLS, 200);
        rule("slime", "corrosion").needs(MOBS_EATEN, 500);

        // our own races (on the scale of the lines above)
        rule("kobold", "strength").needs(EP, 2_000).needs(KILLS, 50);
        rule("kobold", "danger_sense").needs(NEAR_DEATH, 25);
        rule("kobold", "analytical_appraisal").needs(ITEMS_CRAFTED, 500);
        rule("kobold", "shadow_motion").race(OURS + "high_kobold").needs(DARK_KILLS, 1_000);

        rule("insectar", "sense_soundwave").needs(NIGHT_KILLS, 500);
        rule("insectar", "sticky_steel_thread").needs(INSECTS_KILLED, 500);
        rule("insectar", "strengthen_body").needs(EP, 10_000).needs(DAMAGE_TAKEN, 2_500);
        rule("insectar", "steel_strength").needs(EP, 10_000).needs(KILLS, 500);
        rule("insectar", "ultraspeed_regeneration").race(OURS + "insect_lord").needs(NEAR_DEATH, 100);

        rule("elemental", "mana_manipulation").needs(EP, 20_000).needs(SPELLS_CAST, 500);
        rule("elemental", "multilayer_barrier").needs(EP, 25_000).needs(PROJECTILE_DAMAGE_TAKEN, 5_000);
        rule("elemental", "magic_aura").race(OURS + "greater_elemental").needs(EP, 100_000);
        rule("elemental", "chant_annulment").race(OURS + "greater_elemental").needs(SPELLS_CAST, 2_000);

        rule("pixie", "wind_manipulation").needs(BLOCKS_FLOWN, 20_000);
        rule("pixie", "mana_manipulation").needs(EP, 20_000).needs(SPELLS_CAST, 500);
        rule("pixie", "thought_acceleration").needs(EP, 25_000);
        rule("pixie", "chant_annulment").race(OURS + "fairy_noble").needs(SPELLS_CAST, 2_000);

        rule("dryad", "strengthen_body").needs(EP, 10_000).needs(DAMAGE_TAKEN, 2_500);
        rule("dryad", "earth_manipulation").needs(EP, 50_000);
        rule("dryad", "magic_aura").needs(EP, 20_000).needs(SPELLS_CAST, 500);
        rule("dryad", "weather_manipulation").race(OURS + "elder_dryad").mastered("earth_manipulation");
    }

    private GrowthRules() {
    }

    public static List<GrowthRule> all() {
        return Collections.unmodifiableList(RULES);
    }

    /** The line that starts at {@code race} (a race of ours), if one does. */
    public static Optional<String> lineFrom(String race) {
        return Optional.ofNullable(ROOTS.get(race));
    }

    /** The rules a subordinate of {@code line} follows (null or unknown line: the general ones only). */
    public static List<GrowthRule> forLine(String line) {
        return RULES.stream().filter(r -> r.line().equals(GENERAL) || r.line().equals(line)).toList();
    }
}
