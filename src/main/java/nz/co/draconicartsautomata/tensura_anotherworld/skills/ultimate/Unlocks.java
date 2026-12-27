package nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillHelper;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.event.TensuraEntityEvents;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * How each ultimate is reached ({@code docs/design/10-skills.md}, "Unlocking"), as the story has it where it says, a
 * proposal where it doesn't: a unique evolves into its ultimate when its holder awakens (a true demon lord or true
 * hero) or receives the Harvest Festival's gift as a subordinate; the angelic ultimates come to a true hero by the
 * unique most like them; an ultimate mastered grows into its successor once its holder is strong enough; some come
 * to a race (an insect queen, a beast, a daemon) at its awakening. What it evolves from is consumed (the ultimate
 * carries it). Awakenings and gifts are Tensura's events; growth is looked at every second for players, and for their
 * subordinates with the rest of what those grow into.
 */
public final class Unlocks {
    /** When a term is looked at. */
    public enum Occasion {
        /** Awakened as a true demon lord or a true hero. */
        AWAKENING,
        /** Awakened as a true hero. */
        HERO,
        /** The Harvest Festival's gift, as a subordinate of a newly awakened demon lord. */
        GIFT,
        /** At any time (EP and mastery reached). */
        GROWTH
    }

    /** One way to an ultimate. Several terms may lead to one ultimate; a group gives only its first match. */
    public static final class Term {
        final String ultimate;
        final Set<Occasion> when = EnumSet.noneOf(Occasion.class);
        final List<String> from = new ArrayList<>(), also = new ArrayList<>(), needs = new ArrayList<>(), races = new ArrayList<>();
        boolean mastered;
        @Nullable TagKey<ManasRace> raceTag;
        double ep;
        @Nullable String group;

        private Term(String ultimate) {
            this.ultimate = ultimate;
        }

        /** Skills it evolves from - all held (and consumed). */
        Term from(String... skills) { from.addAll(ids(skills)); return this; }
        /** Skills that, if held, go into it too. */
        Term also(String... skills) { also.addAll(ids(skills)); return this; }
        /** Skills that must be held and stay. */
        Term needs(String... skills) { needs.addAll(ids(skills)); return this; }
        /** The {@code from} and {@code needs} skills must be mastered. */
        Term mastered() { mastered = true; return this; }
        Term ep(double minimum) { ep = minimum; return this; }
        Term races(String... ids) { races.addAll(List.of(ids)); return this; }
        Term raceTag(String tag) { raceTag = TagKey.create(RaceAPI.getRaceRegistryKey(), ResourceLocation.parse(tag)); return this; }
        Term at(Occasion... occasions) { when.addAll(List.of(occasions)); return this; }
        Term group(String name) { group = name; return this; }

        public String ultimate() { return ultimate; }
        public Set<Occasion> when() { return when; }
        public List<String> from() { return from; }
        public List<String> needs() { return needs; }
        public double minimumEp() { return ep; }
    }

    private static final List<Term> TERMS = new ArrayList<>();

    private static List<String> ids(String... skills) {
        List<String> out = new ArrayList<>();
        for (String s : skills) out.add(s.contains(":") ? s : "tensura:" + s);
        return out;
    }

    private static Term term(String ultimate) {
        Term t = new Term(ultimate);
        TERMS.add(t);
        return t;
    }

    /** A unique that evolves into the ultimate at an awakening (or as the festival's gift). */
    private static Term evolve(String ultimate, String... uniques) {
        return term(ultimate).from(uniques).at(Occasion.AWAKENING, Occasion.GIFT);
    }

    /** An ultimate (or ultimates) mastered, grown into another once the holder is strong enough. */
    private static Term grow(String ultimate, double ep, String... predecessors) {
        String[] ours = new String[predecessors.length];
        for (int i = 0; i < predecessors.length; i++) ours[i] = Skills.MOD_ID + ":" + predecessors[i];
        return term(ultimate).from(ours).mastered().ep(ep).at(Occasion.GROWTH);
    }

    /** One of Veldanava's angelic ultimates: given to a true hero at the awakening, by the unique most like it. */
    private static Term angelic(String ultimate, String unique) {
        return term(ultimate).from(unique).at(Occasion.HERO);
    }

    static {
        // the Seven Deadly Sins: each from its sin, at the awakening (Guy, Milim, Velzard, Yuuki, Luminous, Dino, Rimuru)
        evolve("lucifer", "pride");
        evolve("satanael", "wrath");
        term("satanael").from("wrath").races("tensura_anotherworld:dragonoid", "tensura_anotherworld:true_dragonoid").at(Occasion.GROWTH);   // Milim was born to it
        evolve("leviathan", "envy");
        evolve("mammon", "greed");
        evolve("asmodeus", "lust");
        evolve("belphegor", "sloth");
        evolve("beelzebuth", "gluttony").also("merciless");
        // virtues and those who hold them
        evolve("raphael", "great_sage").also("degenerate");           // Rimuru's awakening
        evolve("yog_sothoth", "usurper", "infinity_prison");          // Chloe (before Uriel takes the prison)
        evolve("uriel", "infinity_prison");                           // Rimuru's awakening, from Infinity Prison
        evolve("sariel", "unyielding");
        evolve("sandalphon", "murderer");                             // Kondou
        evolve("fortuna", "mathematician");                           // Hinata
        angelic("michael", "oppressor");
        angelic("gabriel", "suppressor");
        angelic("haniel", "healer");
        angelic("israfil", "reflector");
        angelic("jibril", "reaper");
        angelic("metatron", "sniper");
        angelic("raguel", "engorger");
        angelic("melchizedek", "analyst");
        // Rimuru's subordinates at his second festival (Ciel's gifts) - by unique, or by race
        evolve("amaterasu", "commander");                             // Benimaru
        evolve("susanoo", "cook");                                    // Shion
        evolve("tsukuyomi", "shadow_striker");                        // Souei
        evolve("beelzebub", "gourmet", "guardian");                   // Geld
        evolve("azazel", "seeker");                                   // Diablo
        evolve("deus_ex_machina", "reverser");                        // Beretta
        term("hastur").raceTag("tensura:beastfolk").needs("wind_manipulation").at(Occasion.AWAKENING, Occasion.GIFT);    // Ranga
        term("bahamut").raceTag("tensura:beastfolk").needs("gravity_manipulation").at(Occasion.AWAKENING, Occasion.GIFT); // Kumara
        term("proserpina").races("tensura_anotherworld:insect_queen").at(Occasion.AWAKENING, Occasion.GIFT);                            // Apito
        term("mephisto").races("tensura_anotherworld:insect_lord").at(Occasion.AWAKENING, Occasion.GIFT);                               // Zegion
        term("grimoire").raceTag("tensura:human_like").needs("sage").mastered().at(Occasion.AWAKENING, Occasion.GIFT);   // Gadra
        term("necronomicon").raceTag("tensura:undead").needs("sage").mastered().at(Occasion.AWAKENING, Occasion.GIFT);   // Adalmann
        // the three daemon primordials' gifts: one each, by what the daemon is
        term("samael").raceTag("tensura:daemon").needs("poison").at(Occasion.AWAKENING, Occasion.GIFT).group("daemon");      // Ultima
        term("belial").raceTag("tensura:daemon").needs("black_flame").at(Occasion.AWAKENING, Occasion.GIFT).group("daemon");  // Testarossa
        term("sandalphon").raceTag("tensura:daemon").at(Occasion.AWAKENING, Occasion.GIFT).group("daemon");                   // Carrera
        // other lords and gifts
        evolve("faust", "observer");                                  // Veldora's Investigator (Tensura's Observer)
        evolve("agastya", "seer");                                    // from Planner (Tensura's Seer)
        evolve("azi_dahaka", "starved");                              // Vega's Scavenger (Tensura's Starved)
        evolve("mood_maker", "tuner");
        evolve("world_map", "traveler");                              // Mai
        evolve("multiple_weapons", "godly_craftsman");                // Orlia
        evolve("orpheus", "musician");                                // from Optimist and Manipulator
        term("true_hero").from("chosen_one").at(Occasion.HERO);       // Masayuki
        term("indra").needs("lightning_domination").mastered().ep(1_000_000).at(Occasion.GROWTH);
        term("vayu").needs("wind_domination").mastered().ep(1_000_000).at(Occasion.GROWTH);
        // ultimates grown into their successors
        grow("abaddon", 2_000_000, "sandalphon");                     // Carrera
        grow("metis", 2_000_000, "israfil");
        grow("surya", 2_000_000, "metatron");                         // Leon
        grow("terra_mater", 1_000_000, "world_map");                  // Mai
        term("shub_niggurath").needs("tensura_anotherworld:raphael").mastered().ep(2_000_000).at(Occasion.GROWTH);     // Rimuru; Raphael stays
        grow("nodens", 3_000_000, "lucifer");                         // Guy
        grow("nyarlathotep", 3_000_000, "faust");                     // Veldora
        grow("angra_mainyu", 3_000_000, "asmodeus");                  // Luminous
        grow("cthugha", 3_000_000, "raguel", "uriel");                // Velgrynd
        grow("cthulhu", 3_000_000, "gabriel", "leviathan");           // Velzard
    }

    private Unlocks() {
    }

    public static List<Term> terms() {
        return TERMS;
    }

    public static void register() {
        TensuraEntityEvents.AWAKENING_EVENT.register((entity, hero) -> {
            later(entity, () -> {
                IExistence e = TensuraStorages.getExistenceFrom(entity);
                if (e.isTrueHero()) check(entity, Occasion.HERO);
                if (e.isTrueHero() || e.isTrueDemonLord()) check(entity, Occasion.AWAKENING);
            });
            return EventResult.pass();
        });
        TensuraEntityEvents.HARVEST_FESTIVAL_REWARD_EVENT.register(entity -> {
            later(entity, () -> {
                if (TensuraStorages.getExistenceFrom(entity).hasHarvestGift()) check(entity, Occasion.GIFT);
            });
            return EventResult.pass();
        });
    }

    /** After Tensura has finished the awakening (or gift) the event announced - and only if it went through. */
    private static void later(LivingEntity entity, Runnable run) {
        MinecraftServer server = entity.getServer();
        if (server != null) server.tell(new TickTask(server.getTickCount(), run));      // queued: runs after this tick's work
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) check(player, Occasion.GROWTH);
    }

    /** Looks at every term for an occasion; returns the ultimates unlocked. */
    public static List<String> check(LivingEntity entity, Occasion occasion) {
        List<String> got = new ArrayList<>();
        List<String> groupsDone = new ArrayList<>();
        for (Term t : TERMS) {
            if (!t.when.contains(occasion) || t.group != null && groupsDone.contains(t.group)) continue;
            if (!meets(entity, t)) continue;
            if (unlock(entity, t)) {
                got.add(t.ultimate);
                if (t.group != null) groupsDone.add(t.group);
            }
        }
        return got;
    }

    @Nullable
    private static ManasSkill skill(String id) {
        return SkillAPI.getSkillRegistry().get(ResourceLocation.parse(id));
    }

    private static boolean holds(LivingEntity e, String id, boolean mastered) {
        ManasSkill s = skill(id);
        return s != null && (mastered ? SkillUtils.isSkillMastered(e, s) : SkillAPI.getSkillsFrom(e).getSkill(s).filter(i -> i.getMastery() >= 0).isPresent());
    }

    /** Whether a creature meets a term (the ultimate not yet held). */
    public static boolean meets(LivingEntity e, Term t) {
        if (holds(e, Skills.MOD_ID + ":" + t.ultimate, false)) return false;
        for (String s : t.from) if (!holds(e, s, t.mastered)) return false;
        for (String s : t.needs) if (!holds(e, s, t.mastered)) return false;
        if (t.ep > 0 && EnergyHelper.getBaseMaxEP(e) < t.ep) return false;
        if (!t.races.isEmpty() || t.raceTag != null) {
            Optional<ManasRaceInstance> race = RaceAPI.getRaceFrom(e).getRace();
            if (race.isEmpty()) return false;
            if (!t.races.isEmpty() && !t.races.contains(race.get().getRaceId().toString())) return false;
            if (t.raceTag != null && !race.get().is(t.raceTag)) return false;
        }
        return true;
    }

    private static boolean unlock(LivingEntity e, Term t) {
        ManasSkill ultimate = skill(Skills.MOD_ID + ":" + t.ultimate);
        if (ultimate == null) return false;
        // learned first: a refused ultimate leaves the skills it would have grown from alone
        ManasSkillInstance learned = ultimate.createDefaultInstance();
        // Tensura charges magicules for learning, and none left is death: one worn out by its awakening gets it for nothing
        if (!TensuraBridge.affords(e, ultimate)) learned.getOrCreateTag().putBoolean("NoMagiculeCost", true);
        if (!SkillHelper.learnSkill(e, learned)) return false;
        List<String> gone = new ArrayList<>(t.from);
        for (String s : t.also) if (holds(e, s, false)) gone.add(s);
        for (String s : gone) {
            ManasSkill old = skill(s);
            if (old != null) SkillAPI.getSkillsFrom(e).forgetSkill(old);
        }
        // what it carries, now that the old skills (and what they carried) are gone
        if (ultimate instanceof UltimateSkill u) {
            SkillAPI.getSkillsFrom(e).getSkill(ultimate).ifPresent(i -> Components.ensure(e, i, u.def()));
        }
        Component name = ultimate.getChatDisplayName(true);
        Component was = t.from.isEmpty() ? null : skill(t.from.getFirst()).getChatDisplayName(true);
        if (e instanceof Player) {
            e.sendSystemMessage((was == null ? Component.translatable("message.tensura_anotherworld.ultimate_gained", name)
                    : Component.translatable("message.tensura_anotherworld.ultimate_evolved", was, name)).withStyle(ChatFormatting.GOLD));
        } else if (e.getServer() != null && TensuraBridge.owner(e) instanceof UUID owner
                && e.getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer master) {
            String who = TensuraBridge.name(e);
            master.sendSystemMessage((was == null ? Component.translatable("message.tensura_anotherworld.subordinates.ultimate_gained", who, name)
                    : Component.translatable("message.tensura_anotherworld.subordinates.ultimate_evolved", who, was, name)).withStyle(ChatFormatting.GOLD));
        }
        return true;
    }
}
