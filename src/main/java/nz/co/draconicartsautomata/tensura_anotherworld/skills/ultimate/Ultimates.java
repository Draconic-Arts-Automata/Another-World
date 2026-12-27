package nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Ability;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Auras;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Barrier;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Bodies;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Combat;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Craft;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Dominion;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Echo;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Fallen;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Judgment;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Lives;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Manifest;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Moods;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Passive;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Retribution;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Shadows;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Spacetime;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Stasis;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Storms;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Strikes;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.WorldMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Every ultimate that is built, by the story's sub-skills (light novel, via the Tensura wiki - `docs/design/
 * 10-skills.md` has each one's source and what is logged instead of built, with the reason). An ultimate carries the
 * unique it evolved from (its powers grow into the ultimate) and the sub-skills Tensura already has; the rest are
 * this mod's abilities. Magicule costs assume an awakened (demon lord / hero class) user; all tunable here.
 */
public final class Ultimates {
    public static final Map<String, DeferredHolder<ManasSkill, UltimateSkill>> ALL = new LinkedHashMap<>();

    /** Sub-skills most ultimates share. */
    private static final String TA = "thought_acceleration", UP = "universal_perception", DLH = "demon_lord_haki",
            AA = "analytical_appraisal", CA = "chant_annulment", MLB = "multilayer_barrier", SD = "spatial_domination",
            SM = "spatial_manipulation";

    private Ultimates() {
    }

    // --- shared pieces ----------------------------------------------------------------------------------------------

    /** All of Creation: with Analytical Appraisal and Chant Annulment, magic is learnt easily - learning gain doubled. */
    private static Passive allOfCreation() {
        return Auras.attribute("all_of_creation", () -> TensuraAttributes.ABILITY_LEARNING_GAIN, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    /** Future prediction (Tensura's Future Vision: every blow foreseen and dodged, every strike lands true). */
    private static Passive foresight() {
        return Auras.self(() -> TensuraMobEffects.getReference(TensuraMobEffects.FUTURE_VISION), 0, 50);
    }

    /** Metatron's purification of energy: incredible efficiency - magic costs half. */
    private static Passive purification() {
        return Auras.attribute("purification", () -> TensuraAttributes.MAGIC_COST_MULTIPLIER, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static Ability spiritronRay() {
        return Strikes.beam("spiritron_ray", 1500, 100, 48, 60, TensuraDamageTypes.HOLY_DAMAGE, ParticleTypes.END_ROD);
    }

    private static Ability cardinalBeam() {
        return Strikes.beam("cardinal_acceleration.beam", 2000, 160, 64, 70, TensuraDamageTypes.MAGIC_GENERIC, ParticleTypes.FLAME);
    }

    private static Ability cardinalMeteor() {
        return Strikes.meteor(2500, 200, 32, 60);
    }

    private static Ability[] sandalphonModes() {
        return new Ability[]{Judgment.remove(800, 200, 24, 30), Judgment.dispel(600, 160, 24), Judgment.necrosis(1200, 400, 24, 60),
                Strikes.eraser(1500, 300, 24, 40, 0.3), Judgment.judgment(6000, 24, 60, 80, 0.5)};
    }

    /** Asmodeus's command over the passage of life and death (kept by Angra Mainyu, which it grows into): taking life, giving it. */
    private static Ability[] passageOfLife() {
        return new Ability[]{Lives.takeLife(2000, 1200, 24, 0.4F), Lives.giveLife(500, 100, 24)};
    }

    /** ... and once a day, its own back. */
    private static Passive secondLife() {
        return Lives.secondLife("reborn", 0.5F, 24000, 60);
    }

    /** World Map's map (kept by Terra Mater). */
    private static Ability theMap() {
        return new WorldMap.Travel(2000, 600);
    }

    // --- the ultimates ----------------------------------------------------------------------------------------------

    public static void register() {
        // == Seven Deadly Sins series ==
        // Lucifer, Lord of Pride (Guy Crimson; from Pride): the complete reproduction of abilities seen once
        add(UltimateDef.of("lucifer").carries("pride").passives(new Combat.SightCopy(32)));
        // Satanael, Lord of Wrath (Milim): rage-fusion of magicules that never run down; the Wrath self-defence
        add(UltimateDef.of("satanael").passives(Bodies.wrathEngine(), Bodies.berserkGuard(0.25F, 30, 300)));
        // Leviathan, Lord of Envy (Velzard): degradation of an opponent's abilities, by the user's power
        add(UltimateDef.of("leviathan").passives(Combat.degradation(16)));
        // Mammon, Lord of Greed (Yuuki; from Greed)
        add(UltimateDef.of("mammon").carries("greed", TA, MLB));
        // Asmodeus, Lord of Lust (Luminous; from Lust): Energy Drain and Re-birth are Lust's; it sees life force and commands its passage
        add(UltimateDef.of("asmodeus").carries("lust").modes(passageOfLife()).passives(new Lives.LifeSight(32), secondLife()));
        // Belphegor, Lord of Sloth (Dino; from Sloth): absolute domination over those with wisdom and emotions; Fallen Strike
        add(UltimateDef.of("belphegor").carries("sloth", TA).modes(Dominion.absoluteDomination(3000, 600, 24, 300)));
        // Beelzebuth, Lord of Gluttony (Rimuru; from Gluttony and Merciless): Predation, Stomach, Isolation, Mimicry,
        // Corrosion, Food Chain (Provide / Receive) are Gluttony's; Soul Consumption is Merciless's
        add(UltimateDef.of("beelzebuth").carries("gluttony", "merciless").modes(Strikes.devour(5000, 1800, 14, 80, 0.2)));

        // == Seven Heavenly Virtues series ==
        // Raphael, Lord of Wisdom (Rimuru; from Great Sage and Degenerate)
        add(UltimateDef.of("raphael").carries("great_sage", "degenerate", TA, AA, CA).passives(allOfCreation()));
        // Uriel, Lord of Vows (Rimuru; from Infinity Prison): Universal Barrier / Absolute Guard
        add(UltimateDef.of("uriel").carries("infinity_prison", "law_manipulation", SD).passives(Barrier.absoluteGuard()));
        // Michael, Lord of Justice (Rudra): Castle Guard and Kingly Domination
        add(UltimateDef.of("michael").modes(Dominion.kinglyDomination(1000, 200, 24)).passives(Dominion.castleGuard(12, 300)));
        // Gabriel, Lord of Patience (Velzard): fixation of states - Snow Crystal, Fixation, Time Stop
        add(UltimateDef.of("gabriel").modes(Stasis.snowCrystal(6000, 1200, 16, 10), Stasis.fixation(1500, 300, 24, 15),
                Stasis.timeStop(10000, 2400, 32, 8)));
        // Raguel, Lord of Charity (Velgrynd): Amplification, Cardinal Acceleration
        add(UltimateDef.of("raguel").carries(TA, MLB).modes(Craft.amplify(1500, 100, 16, 60, 5), Craft.amplifyStrike(1000, 100, 30, 5),
                cardinalBeam(), cardinalMeteor()));
        // Sariel, Lord of Hope (Chloe; from Unyielding)
        add(UltimateDef.of("sariel").carries("unyielding").passives(Lives.hope(1.5F), Lives.secondLife("hope", 0, 6000, 40)));
        // Haniel, Lord of Glory (Garasha): ascertains enemy movements, converts attack and defence, heals all wounds
        add(UltimateDef.of("haniel").modes(Craft.conversion(300, 40, 0.5)).passives(foresight(), Bodies.regeneration(0.1F, false)));
        // Metatron, Lord of Purity (Leon): purification of energy, spiritrons wielded
        add(UltimateDef.of("metatron").modes(spiritronRay()).passives(purification()));
        // Sandalphon, Lord of Judgment (Kondou, Carrera; from Murderer): Remove, Dispel, Necrosis, Eraser, Judgment
        add(UltimateDef.of("sandalphon").modes(sandalphonModes()));
        // Jibril, Lord of Rigor (Pico): the body reproduces all damage it ever inflicted on the defeated
        add(UltimateDef.of("jibril").modes(Retribution.retribution(3000, 1200, 24)));
        // Melchizedek, Lord of Dominion: instantly analyses the target's power and puts it under control
        add(UltimateDef.of("melchizedek").modes(Dominion.analyseAndControl(2000, 400, 24, 300)));
        // Israfil, Lord of Trials (Zalario): spatial management; Distortion Field
        add(UltimateDef.of("israfil").carries(SD).passives(Barrier.distortionField()));

        // == Evolutions of those ==
        // Abaddon, Lord of Destruction (Carrera; from Sandalphon): attacks disrupt space and pass Distortion Field
        add(UltimateDef.of("abaddon").carries(TA, UP, DLH).modes(sandalphonModes())
                .passives(Barrier.multidimensional(), new Combat.BarrierBreaker(10)));
        // Metis, Lord of Retribution (from Israfil): what the field stops comes back
        add(UltimateDef.of("metis").carries(SD).passives(Barrier.returningField(0.5F)));
        // Surya, Lord of Brilliance (Leon; from Metatron)
        add(UltimateDef.of("surya").modes(spiritronRay(), Storms.sun(8000, 6000, 9, 20, 30, 12, 0.04F)).passives(purification()));
        // Cthugha, Lord of Divine Flames (Velgrynd; from Raguel and Uriel)
        add(UltimateDef.of("cthugha").carries(TA).modes(cardinalBeam(), cardinalMeteor(), Spacetime.instantMotion(1000, 100),
                Spacetime.spacetimeConnection(2000, 200, 32), Spacetime.spacetimeLeap(5000, 600)).passives(Barrier.multidimensional()));
        // Cthulhu, Lord of Divine Ice (Velzard; from Gabriel and Leviathan): Fixation and Absorption
        add(UltimateDef.of("cthulhu").modes(Stasis.fixation(1500, 300, 24, 15)).passives(Combat.absorption(16, 0.02)));
        // Nodens, God of Abyss (Guy; from Lucifer)
        add(UltimateDef.of("nodens").carries("pride", TA, UP, DLH).modes(Spacetime.instantMotion(1000, 100))
                .passives(new Combat.SightCopy(32), Barrier.multidimensional()));
        // Yog-Sothoth, Lord of Spacetime (Chloe; from Usurper, Infinity Prison...): Copy, Seize, Infinity Prison, Time Stop
        add(UltimateDef.of("yog_sothoth").carries("usurper", "infinity_prison").modes(Stasis.timeStop(10000, 2400, 32, 8)));
        // Nyarlathotep, Lord of Chaos (Veldora; from Faust)
        add(UltimateDef.of("nyarlathotep").carries("observer", TA, AA).passives(allOfCreation(), Bodies.intangible(300), Barrier.multidimensional()));

        // == Other lords ==
        // Faust, Lord of Investigation (Veldora): Probability Manipulation, Danger Prediction (Observer's)
        add(UltimateDef.of("faust").carries("observer", TA, AA).passives(allOfCreation(), Bodies.intangible(300)));
        // Fortuna, Lord of Odds (Hinata; from Mathematician): prediction beyond Future Attack Prediction
        add(UltimateDef.of("fortuna").carries("mathematician", TA, UP, "sacred_haki").passives(foresight(), Barrier.multidimensional(), allOfCreation()));
        // Agastya, Book of Prophecy: predicts a few seconds into the future
        add(UltimateDef.of("agastya").passives(foresight()));
        // Susanoo, Lord of Tyranny (Shion; from Cook): counters energy with its own and steals it; Chaotic Fate is Cook's
        add(UltimateDef.of("susanoo").carries("cook", TA, UP, DLH, "infinite_regeneration")
                .passives(Combat.energyCounter(0.5F, 0.02), Barrier.multidimensional()));
        // Amaterasu, Lord of Shimmering Flame (Benimaru; from Commander): the haze body and the sun's superheated flame
        add(UltimateDef.of("amaterasu").carries("commander", TA, UP, DLH, MLB, SD).passives(Bodies.intangible(250), Bodies.searingStrikes(0.5F, 8)));
        // Hastur, Lord of Starwind (Ranga)
        add(UltimateDef.of("hastur").carries(TA, UP, DLH, "weather_domination", "sound_domination", "wind_domination", SD, MLB)
                .modes(Storms.starwindStorm(6000, 6000, 20, 60, 12, 25), Storms.rideWind(500, 60, 10, 2.4)));
        // Bahamut, Lord of Mythical Beasts (Kumara): planets, gravity over a wide area
        add(UltimateDef.of("bahamut").carries(TA, UP, DLH, "gravity_domination", SD, MLB)
                .modes(Storms.gravityCrush(4000, 1200, 32, 8, 5, 10), Storms.littleStar(7000, 3600, 48, 8, 140)));
        // Deus Ex Machina, Lord of Machine Gods (Beretta; from Reverser): Mineral Domination, Earth
        add(UltimateDef.of("deus_ex_machina").carries("reverser", TA, UP, DLH, SM, MLB).modes(Craft.earthTransmutation(200, 10, 8))
                .passives(Combat.mineralDomination()));
        // Indra, Lord of Thunderstorm: lightning fully controlled; the body becomes lightning
        add(UltimateDef.of("indra").carries("lightning_domination").passives(Bodies.lightningBody(1.5, 0.5F)));
        // Vayu, Lord of Heavenly Wind: speed, the atmosphere, footholds in the sky
        add(UltimateDef.of("vayu").carries("wind_domination").passives(
                Auras.attribute("vayu_speed", () -> Attributes.MOVEMENT_SPEED, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), Bodies.skyFootholds()));
        // Samael, Lord of Deathly Poison (Ultima): weakness analysis, lethal dose, Death
        add(UltimateDef.of("samael").carries(TA, UP, DLH).modes(Strikes.lethalDose(1500, 300, 24, 30), Strikes.death(8000, 2400, 24))
                .passives(Barrier.multidimensional()));
        // Azazel, Lord of Temptation (Diablo; from Seeker)
        add(UltimateDef.of("azazel").carries("seeker", TA, UP, DLH).passives(Barrier.multidimensional(), allOfCreation()));
        // Belial, Lord of the Underworld (Testarossa): Nihilistic End
        add(UltimateDef.of("belial").carries(TA, UP, DLH).modes(Strikes.nihilisticEnd(8000, 2400, 24, 0.5F, 10))
                .passives(Barrier.multidimensional(), allOfCreation()));
        // Mephisto, Lord of Fantasy (Zegion): Water and Thunder Domination
        add(UltimateDef.of("mephisto").carries(TA, UP, DLH, "water_domination", "lightning_domination").passives(Barrier.multidimensional(), allOfCreation()));
        // Angra Mainyu, Lord of Vice (Luminous): Eternal Twilight
        add(UltimateDef.of("angra_mainyu").carries(TA, UP, AA).modes(Stasis.eternalTwilight(8000, 2400, 24, 60, 0.05)).modes(passageOfLife())
                .passives(Barrier.multidimensional(), new Lives.LifeSight(32), secondLife()));
        // Azi Dahaka, Lord of Evil Dragons (Vega): Infinite Eater and Power Absorption
        add(UltimateDef.of("azi_dahaka").carries(AA, MLB).modes(Strikes.infiniteEater(5000, 1200, 16, 0.1)));

        // == Ultimate gifts and enchantments ==
        // Tsukuyomi, Lord of Moonshade (Souei; from Shadow Striker): Insta-Kill, Ultraspeed Action are Shadow Striker's
        add(UltimateDef.of("tsukuyomi").carries("shadow_striker", TA, UP, SM, MLB).modes(Shadows.shadowStep(1000, 40, 48), Shadows.shadowDouble(4000, 2400, 30)));
        // Proserpina, Queen Worship (Apito): Ultra Sense
        add(UltimateDef.of("proserpina").carries(TA, "magic_sense", SD, MLB, SM).modes(Spacetime.ultraSense(100, 100, 8)));
        // Beelzebub, Lord of Gourmet (Geld; from Gourmet and Guardian): Iron Wall, Protection Conferment, Ultraspeed Regeneration
        add(UltimateDef.of("beelzebub").carries("gourmet", "guardian", TA, "magic_sense", DLH, SM, MLB).passives(Bodies.regeneration(0.05F, true)));
        // Grimoire / Necronomicon, Books of Magic (Gadra / Adalmann)
        add(UltimateDef.of("grimoire").carries(TA, UP, DLH, CA, AA, "mental_crush").passives(allOfCreation(), new Echo.Twice()));
        add(UltimateDef.of("necronomicon").carries(TA, UP, DLH, CA, AA, "mental_crush").modes(Fallen.raise(6000, 6000, 5, 60, 0.5F))
                .passives(allOfCreation(), new Fallen.Mourner(48)));
        // Mood Maker, Lord of Psychology (from Tuner)
        add(UltimateDef.of("mood_maker").carries("tuner", TA, SM, MLB).modes(Moods.mood(3000, 1800, 24, 60), Moods.undo(8000, 24000)).passives(new Moods.Memory()));
        // True Hero, Lord of Heroes (from Chosen One): Hero's Haki and the hero's luck
        add(UltimateDef.of("true_hero").carries("chosen_one", "hero_haki").passives(new Combat.HeroLuck(16)));
        // World Map, Lord of Topography (Mai; from Traveler): Instant Motion, Stardust Rain are Traveler's
        add(UltimateDef.of("world_map").carries("traveler", SD).modes(theMap()));
        // Terra Mater, Lord of Cosmos (Mai; from World Map): Spacetime Leap
        add(UltimateDef.of("terra_mater").carries("traveler", SD).modes(Spacetime.spacetimeLeap(5000, 600), theMap()));
        // Multiple Weapons, Lord of Martial Creation (Orlia, Vega, Jahil): god-grade gear in any form, a few at once, gone at death
        add(UltimateDef.of("multiple_weapons").modes(Manifest.materialise(20000, 60, 3),
                Manifest.dismiss()));
        // Orpheus, Optimistic Performer (from Optimist and Manipulator)
        // Shub-Niggurath, Lord of Harvest (Rimuru): Skill Gift - its holder can give uniques, and more of them (subordinates' gifts)
        add(UltimateDef.of("shub_niggurath").modes(Dominion.skillGift(24)));
        add(UltimateDef.of("orpheus").modes(Craft.optimistGift(3000, 600, 16, 60)).passives(Bodies.optimist(0.05, 20)));
    }

    private static void add(UltimateDef def) {
        ALL.put(def.id(), Skills.SKILLS.register(def.id(), () -> new UltimateSkill(def)));
    }
}
