package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import io.github.manasmods.manascore.race.api.ManasRace.Difficulty;
import java.util.ArrayList;
import java.util.List;

/**
 * What one of our races is: its numbers, its place in a line (which races it comes from and goes to), what it takes
 * to evolve into it, its skills and what it does. {@link RaceLines} writes them; {@link LineRace} plays them.
 * Ids are full race ids ({@code tensura_anotherworld:medium_elemental}, {@code tensura:beast_lord}); names, descriptions and race tags
 * are data ({@code scripts/gen-data.py}).
 */
public final class Spec {
    /** What a race's ability key does ({@link RaceAbilities}, {@link KeyPowers}). */
    public enum Ability {
        NONE(false), FLIGHT(false), SUMMON_INSECTS(false),
        SHELL(false), LUNGE(false), WING_BURST(false), RALLY(false), PRESSURE(false), ROOTS(false), DRIFT(false),
        SCENT(true), HOWL(true), POUNCE(true), SLAM(true), LEAP(true);

        /** Kept when the race evolves into one of Tensura's, which have no ability of their own (a Beast Lord). */
        final boolean kept;

        Ability(boolean kept) {
            this.kept = kept;
        }
    }

    /** One evolution requirement and its weight (the weights of what is met add up; 100 evolves). */
    public record Req(Kind kind, double amount, String item, float weight) {
        public enum Kind { EP, AWAKENED, NAMED, CARRYING, CONSUMED }
    }

    final String id;
    final Difficulty difficulty;
    final Stats stats;
    final List<String> from = new ArrayList<>();
    final List<String> next = new ArrayList<>();
    /** Tensura races this one stands in front of: they leave the next-list of the race it comes from. */
    final List<String> before = new ArrayList<>();
    String awakening;
    final List<Req> requirements = new ArrayList<>();
    final List<String> skills = new ArrayList<>();
    /** 1-4: an elemental's stage (its element's skills); 0: no element. */
    int elementStage;
    /** Home world (respawn): the Spirit World for spirit-born races. */
    boolean spiritBorn;
    Ability ability = Ability.NONE;
    /** Which stage of its line's ability this race has (later stages reach further and last longer). */
    int abilityStage = 1;
    /** An in-between stage: the Tensura race whose ability and nature it keeps (null: none). */
    String like;
    /** Insectars: the natural counter to daemons. */
    boolean daemonBane;
    /** Dryads: strong in their grove. */
    boolean grove;

    Spec(String id, Difficulty difficulty, Stats stats) {
        this.id = id;
        this.difficulty = difficulty;
        this.stats = stats;
    }

    Spec from(String... ids) { from.addAll(List.of(ids)); return this; }
    Spec next(String... ids) { next.addAll(List.of(ids)); return this; }
    Spec before(String... ids) { before.addAll(List.of(ids)); return this; }
    Spec awakening(String id) { this.awakening = id; return this; }
    Spec skills(String... ids) { skills.addAll(List.of(ids)); return this; }
    Spec element(int stage) { this.elementStage = stage; return this; }
    Spec spiritBorn() { this.spiritBorn = true; return this; }
    Spec ability(Ability ability) { return ability(ability, 1); }
    Spec ability(Ability ability, int stage) { this.ability = ability; this.abilityStage = stage; return this; }
    Spec like(String id) { this.like = id; return this; }
    Spec daemonBane() { this.daemonBane = true; return this; }
    Spec grove() { this.grove = true; return this; }

    Spec ep(double amount, float weight) { requirements.add(new Req(Req.Kind.EP, amount, null, weight)); return this; }
    Spec awakened(float weight) { requirements.add(new Req(Req.Kind.AWAKENED, 0, null, weight)); return this; }
    Spec named(float weight) { requirements.add(new Req(Req.Kind.NAMED, 0, null, weight)); return this; }
    Spec carrying(String item, int count, float weight) { requirements.add(new Req(Req.Kind.CARRYING, count, item, weight)); return this; }
    Spec consumed(String item, int count, float weight) { requirements.add(new Req(Req.Kind.CONSUMED, count, item, weight)); return this; }

    public String id() {
        return id;
    }

    public List<String> from() {
        return from;
    }

    public List<String> next() {
        return next;
    }

    public Ability ability() {
        return ability;
    }

    public int elementStage() {
        return elementStage;
    }

    /** The Tensura race an in-between stage keeps the ways of (null: none). */
    public String like() {
        return like;
    }

    public List<String> before() {
        return before;
    }

    public List<Req> requirements() {
        return requirements;
    }

    /** A spirit born in the Spirit World (an elemental, until it incarnates). */
    public boolean isSpiritBorn() {
        return spiritBorn;
    }
}
