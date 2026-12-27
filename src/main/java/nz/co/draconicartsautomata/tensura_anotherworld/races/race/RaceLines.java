package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.ManasRace.Difficulty;
import io.github.manasmods.manascore.race.api.RaceAPI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Every race of ours ({@code docs/design/11-races.md}): the elementals and the fairies they become, the insectars, the
 * kobolds, the dragonoids, and the stages and branches that lengthen Tensura's own lines. Numbers follow Tensura's own
 * scale (a mortal starts near 1-3k EP, an enlightened / greater stage near 100k, a saint or lord 400k, divine 2M).
 */
public final class RaceLines {
    public static final DeferredRegister<ManasRace> RACES = DeferredRegister.create(RaceAPI.getRaceRegistryKey(), Races.MOD_ID);
    /** Every spec by race id, in the order written. */
    public static final Map<String, Spec> SPECS = new LinkedHashMap<>();
    /** Our races a new character can start as (added to Tensura's race selection). */
    public static final List<String> STARTING = new ArrayList<>();

    private static final String NS = "tensura_anotherworld:";

    private RaceLines() {
    }

    private static Spec spec(String id, Difficulty difficulty, Stats stats) {
        Spec s = new Spec(id, difficulty, stats);
        SPECS.put(id, s);
        return s;
    }

    private static Spec start(String id, Difficulty difficulty, Stats stats) {
        STARTING.add(id);
        return spec(id, difficulty, stats);
    }

    static {
        elementals();
        fairies();
        insectars();
        kobolds();
        dragonoids();
        tensuraStages();
    }

    /** Lesser -> Medium -> Greater -> Elemental Lord (the awakening step); born in the Spirit World. */
    private static void elementals() {
        start("tensura_anotherworld:lesser_elemental", Difficulty.INTERMEDIATE, Stats.of(300, 600, 2500, 4000).body(-4, 40, 0).size(-0.25).speed(0.01))
                .next("tensura_anotherworld:medium_elemental").element(1).spiritBorn().ability(Spec.Ability.DRIFT).skills("tensura:magic_sense");
        spec("tensura_anotherworld:medium_elemental", Difficulty.INTERMEDIATE, Stats.of(3000, 3000, 12000, 15000).body(20, 150, 0.5).speed(0.02))
                .from("tensura_anotherworld:lesser_elemental").next("tensura_anotherworld:greater_elemental", "tensura_anotherworld:pixie", "tensura_anotherworld:dryad")
                .ep(15000, 100).element(2).spiritBorn().ability(Spec.Ability.FLIGHT).skills("tensura:magic_sense");
        spec("tensura_anotherworld:greater_elemental", Difficulty.INTERMEDIATE, Stats.of(40000, 40000, 120000, 120000).body(100, 700, 2).speed(0.03))
                .from("tensura_anotherworld:medium_elemental").next("tensura_anotherworld:elemental_lord").awakening("tensura_anotherworld:elemental_lord")
                .ep(140000, 100).element(3).spiritBorn().ability(Spec.Ability.FLIGHT).skills("tensura:magic_sense", "tensura:magic_resistance");
        spec("tensura_anotherworld:elemental_lord", Difficulty.INTERMEDIATE, Stats.of(300000, 300000, 600000, 600000).body(600, 4000, 3.5).speed(0.05))
                .from("tensura_anotherworld:greater_elemental")
                .awakened(50).ep(600000, 50).carrying(NS + "elemental_lord_core", 1, 50)
                .element(4).spiritBorn().ability(Spec.Ability.FLIGHT).skills("tensura:magic_sense", "tensura:magic_nullification", "tensura:magic_aura");
    }

    /**
     * An elemental incarnates into a vessel: pixie -> fairy noble -> fairy queen; dryad -> elder dryad -> dryad sovereign.
     * They keep growing in the element they were: the first holds a medium elemental's, the last a lord's.
     */
    private static void fairies() {
        spec("tensura_anotherworld:pixie", Difficulty.INTERMEDIATE, Stats.of(1000, 1500, 18000, 22000).body(-6, 80, -0.3).size(-0.5).speed(0.03))
                .from("tensura_anotherworld:medium_elemental").next("tensura_anotherworld:fairy_noble")
                .ep(15000, 50).carrying(NS + "fairy_vessel", 1, 50).element(2).ability(Spec.Ability.FLIGHT).skills("tensura:charm", "tensura:magic_sense");
        spec("tensura_anotherworld:fairy_noble", Difficulty.INTERMEDIATE, Stats.of(60000, 60000, 150000, 150000).body(60, 500, 0.5).size(-0.4).speed(0.04))
                .from("tensura_anotherworld:pixie").next("tensura_anotherworld:fairy_queen")
                .ep(200000, 100).element(3).ability(Spec.Ability.FLIGHT).skills("tensura:charm", "tensura:magic_sense", "tensura:unpredictability", "tensura:magic_aura");
        spec("tensura_anotherworld:fairy_queen", Difficulty.INTERMEDIATE, Stats.of(400000, 400000, 800000, 800000).body(500, 4000, 2).size(-0.3).speed(0.06))
                .from("tensura_anotherworld:fairy_noble")
                .ep(1200000, 50).named(50).element(4).ability(Spec.Ability.FLIGHT)
                .skills("tensura:charm", "tensura:magic_sense", "tensura:unpredictability", "tensura:magic_aura", "tensura:multilayer_barrier", "tensura:majesty");
        spec("tensura_anotherworld:dryad", Difficulty.INTERMEDIATE, Stats.of(2000, 3000, 14000, 16000).body(20, 120, 0).speed(-0.01))
                .from("tensura_anotherworld:medium_elemental").next("tensura_anotherworld:elder_dryad")
                .ep(15000, 50).carrying(NS + "dryas_heartwood", 1, 50).element(2).grove().ability(Spec.Ability.ROOTS).skills("tensura:self_regeneration", "tensura:magic_sense");
        spec("tensura_anotherworld:elder_dryad", Difficulty.INTERMEDIATE, Stats.of(80000, 80000, 120000, 120000).body(120, 600, 1).speed(-0.01))
                .from("tensura_anotherworld:dryad").next("tensura_anotherworld:dryad_sovereign")
                .ep(200000, 100).element(3).grove().ability(Spec.Ability.ROOTS, 2).skills("tensura:ultraspeed_regeneration", "tensura:magic_sense", "tensura:earth_manipulation");
        spec("tensura_anotherworld:dryad_sovereign", Difficulty.INTERMEDIATE, Stats.of(400000, 400000, 600000, 600000).body(700, 4000, 2).speed(0.02))
                .from("tensura_anotherworld:elder_dryad")
                .ep(1000000, 50).named(50).element(4).grove().ability(Spec.Ability.ROOTS, 3)
                .skills("tensura:infinite_regeneration", "tensura:magic_sense", "tensura:earth_domination", "tensura:majesty");
    }

    /** Insectar (a kind each) -> Greater Insectar -> Insect Lord (awakening); the rare Queen breed raises insect armies. */
    private static void insectars() {
        String[][] kinds = {
                // kind, first skills, greater skill
                {"beetle", "tensura:body_armor", "tensura:physical_attack_resistance"},
                {"mantis", "tensura:strength", "tensura:sense_soundwave"},
                {"wasp", "tensura:poison", "tensura:paralysis"},
                {"ant", "tensura:telepathy", "tensura:steel_strength"},
        };
        for (String[] k : kinds) {
            String kind = k[0], insectar = "tensura_anotherworld:" + kind + "_insectar", greater = "tensura_anotherworld:greater_" + kind + "_insectar";
            Stats first = switch (kind) {
                case "beetle" -> Stats.of(1500, 2500, 600, 900).body(10, 30, 1).knockback(0.4).speed(-0.01);
                case "mantis" -> Stats.of(1800, 2800, 500, 800).body(2, 20, 2.5).attackSpeed(0.4).speed(0.03);
                case "wasp" -> Stats.of(1200, 2000, 900, 1300).body(0, 20, 1).speed(0.03);
                default -> Stats.of(1500, 2500, 700, 1000).body(6, 25, 1.5).knockback(0.2);
            };
            Stats second = switch (kind) {
                case "beetle" -> Stats.of(16000, 16000, 6000, 6000).body(60, 160, 2).knockback(0.6);
                case "mantis" -> Stats.of(18000, 18000, 5000, 5000).body(30, 120, 4.5).attackSpeed(0.6).speed(0.04);
                case "wasp" -> Stats.of(12000, 12000, 10000, 10000).body(24, 120, 2).speed(0.05);
                default -> Stats.of(15000, 15000, 7000, 7000).body(40, 140, 3).knockback(0.3);
            };
            Spec.Ability ability = switch (kind) {
                case "beetle" -> Spec.Ability.SHELL;
                case "mantis" -> Spec.Ability.LUNGE;
                case "wasp" -> Spec.Ability.WING_BURST;
                default -> Spec.Ability.RALLY;
            };
            start(insectar, Difficulty.INTERMEDIATE, first).next(greater).daemonBane().ability(ability).skills("tensura:magic_resistance", k[1]);
            spec(greater, Difficulty.INTERMEDIATE, second).from(insectar).next("tensura_anotherworld:insect_lord", "tensura_anotherworld:insect_queen")
                    .awakening("tensura_anotherworld:insect_lord").ep(20000, 100).daemonBane().ability(ability, 2)
                    .skills("tensura:magic_resistance", k[1], k[2], "tensura:abnormal_condition_resistance");
        }
        String[] greaters = {"tensura_anotherworld:greater_beetle_insectar", "tensura_anotherworld:greater_mantis_insectar", "tensura_anotherworld:greater_wasp_insectar", "tensura_anotherworld:greater_ant_insectar"};
        spec("tensura_anotherworld:insect_queen", Difficulty.HARD, Stats.of(100000, 100000, 200000, 200000).body(200, 1000, 1.5).size(0.15))
                .from(greaters).next("tensura_anotherworld:insect_lord").awakening("tensura_anotherworld:insect_lord")
                .ep(150000, 50).carrying(NS + "royal_jelly", 8, 50).daemonBane().ability(Spec.Ability.SUMMON_INSECTS)
                .skills("tensura:magic_resistance", "tensura:telepathy", "tensura:thought_communication", "tensura:abnormal_condition_resistance");
        List<String> lordFrom = new ArrayList<>(List.of(greaters));
        lordFrom.add("tensura_anotherworld:insect_queen");
        spec("tensura_anotherworld:insect_lord", Difficulty.INTERMEDIATE, Stats.of(300000, 300000, 300000, 300000).body(600, 3500, 4).speed(0.04))
                .from(lordFrom.toArray(String[]::new))
                .awakened(50).ep(600000, 50).named(50).daemonBane().ability(Spec.Ability.PRESSURE)
                .skills("tensura:magic_nullification", "tensura:abnormal_condition_resistance", "tensura:haki", "tensura:telepathy");
    }

    /** Kobold -> High Kobold -> back toward the lycanthrope, joining Tensura's beastfolk at Beast Lord. */
    private static void kobolds() {
        start("tensura_anotherworld:kobold", Difficulty.EASY, Stats.of(300, 500, 200, 400).body(-4, 5, -0.3).size(-0.3).speed(0.02))
                .next("tensura_anotherworld:high_kobold").ability(Spec.Ability.SCENT).skills("tensura:farsight", "tensura:self_regeneration");
        spec("tensura_anotherworld:high_kobold", Difficulty.EASY, Stats.of(2500, 2500, 1500, 1500).body(6, 30, 0.5).size(-0.15).speed(0.03))
                .from("tensura_anotherworld:kobold").next("tensura:beast_lord").ep(5000, 100).ability(Spec.Ability.SCENT, 2)
                .skills("tensura:farsight", "tensura:self_regeneration", "tensura:strength");
    }

    /** Not a starting race: a True Dragon's power taken into a dragonewt or a saint. Dragonoid -> True Dragonoid. */
    private static void dragonoids() {
        spec("tensura_anotherworld:dragonoid", Difficulty.HARD, Stats.of(800000, 800000, 800000, 800000).body(800, 5000, 5).speed(0.08))
                .from("tensura:true_dragonewt", "tensura:human_saint").next("tensura_anotherworld:true_dragonoid")
                .ep(1000000, 50).carrying(NS + "true_dragon_factor", 1, 50).ability(Spec.Ability.FLIGHT)
                .skills("tensura:dragon_mode", "tensura:dragon_skin", "tensura:dragon_eye", "tensura:dragon_ear", "tensura:flame_breath");
        spec("tensura_anotherworld:true_dragonoid", Difficulty.HARD, Stats.of(1500000, 1500000, 1500000, 1500000).body(1300, 8000, 8).speed(0.1))
                .from("tensura_anotherworld:dragonoid").awakening("tensura_anotherworld:true_dragonoid")
                .ep(3000000, 50).awakened(50).ability(Spec.Ability.FLIGHT)
                .skills("tensura:dragon_mode", "tensura:dragon_skin", "tensura:dragon_eye", "tensura:dragon_ear", "tensura:flame_breath",
                        "tensura:demon_lord_haki", "tensura:magic_aura");
    }

    /**
     * Tensura's lines lengthened: a stage between a mortal race and its enlightened / greater stage (the long climb from
     * a few thousand EP to a hundred thousand), and the beastfolk branching by animal before Beast Lord.
     */
    private static void tensuraStages() {
        between("tensura_anotherworld:high_human", "tensura:human", "tensura:enlightened_human", Stats.of(14000, 14000, 6000, 6000).body(20, 60, 0.5), "tensura:strength");
        between("tensura_anotherworld:high_elf", "tensura:elf", "tensura:enlightened_elf", Stats.of(6000, 6000, 14000, 14000).body(12, 60, 0.3).speed(0.02), "tensura:magic_sense");
        between("tensura_anotherworld:high_dwarf", "tensura:dwarf", "tensura:enlightened_dwarf", Stats.of(16000, 16000, 4000, 4000).body(30, 70, 1).size(-0.3), "tensura:strength");
        between("tensura_anotherworld:high_merfolk", "tensura:merfolk", "tensura:enlightened_merfolk", Stats.of(9000, 9000, 11000, 11000).body(20, 70, 0.5).swim(0.3), "tensura:hydraulic_propulsion");
        between("tensura_anotherworld:goblin_lord", "tensura:hobgoblin", "tensura:enlightened_hobgoblin", Stats.of(10000, 10000, 10000, 10000).body(20, 60, 0.5), "tensura:strength");
        between("tensura_anotherworld:high_harpy", "tensura:harpy", "tensura:harpy_queen", Stats.of(6000, 6000, 14000, 14000).body(30, 70, 0.5).speed(0.02), "tensura:farsight");
        between("tensura_anotherworld:greater_giant", "tensura:giant", "tensura:ancient_giant", Stats.of(30000, 30000, 30000, 30000).body(120, 300, 6).size(0.5), "tensura:steel_strength");
        between("tensura_anotherworld:greater_wight", "tensura:wight", "tensura:wight_king", Stats.of(8000, 8000, 22000, 22000).body(30, 120, 0.5), "tensura:magic_sense");
        between("tensura_anotherworld:greater_dragonewt", "tensura:dragonewt", "tensura:true_dragonewt", Stats.of(80000, 80000, 40000, 40000).body(160, 900, 2).speed(0.04), "tensura:scale_armor");
        // beastfolk by animal (each then becomes a Beast Lord)
        String[][] animals = {{"wolf", "tensura:farsight"}, {"tiger", "tensura:strength"}, {"bear", "tensura:steel_strength"}, {"rabbit", "tensura:sense_soundwave"}};
        for (String[] a : animals) {
            Stats s = switch (a[0]) {
                case "wolf" -> Stats.of(12000, 12000, 4000, 4000).body(20, 60, 1).speed(0.07);
                case "tiger" -> Stats.of(14000, 14000, 3000, 3000).body(24, 60, 2).speed(0.06);
                case "bear" -> Stats.of(15000, 15000, 3000, 3000).body(40, 70, 1.5).knockback(0.3).speed(0.04);
                default -> Stats.of(10000, 10000, 6000, 6000).body(10, 60, 0.5).speed(0.09);
            };
            Spec.Ability ability = switch (a[0]) {
                case "wolf" -> Spec.Ability.HOWL;
                case "tiger" -> Spec.Ability.POUNCE;
                case "bear" -> Spec.Ability.SLAM;
                default -> Spec.Ability.LEAP;
            };
            between("tensura_anotherworld:" + a[0] + "_lycanthrope", "tensura:beastfolk", "tensura:beast_lord", s,
                    "tensura:beast_transformation", "tensura:self_regeneration", a[1]).ability(ability);
        }
    }

    /** A stage between a Tensura race and its next one, which it replaces in the earlier race's evolutions. */
    private static Spec between(String id, String from, String to, Stats stats, String... skills) {
        return spec(id, Difficulty.EASY, stats).from(from).next(to).before(to).ep(stats.getMinAura() + stats.getMinMagicule(), 100).skills(skills).like(from);
    }

    public static void register(IEventBus modBus) {
        for (Spec s : SPECS.values()) RACES.register(s.id().substring(NS.length()), () -> new LineRace(s));
        RACES.register(modBus);
    }
}
