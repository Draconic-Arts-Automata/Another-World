package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * One way a subordinate grows into a skill: the stats it needs (defaults - the config holds the numbers in use), and
 * optionally a race it must have reached in its line and a skill it must have mastered. {@code line} is
 * {@link GrowthRules#GENERAL} for any race.
 */
public final class GrowthRule {
    private final String line, skill;
    private final Map<Stat, Double> needs = new LinkedHashMap<>();
    private @Nullable String race, mastered;

    GrowthRule(String line, String skill) {
        this.line = line;
        this.skill = skill.contains(":") ? skill : "tensura:" + skill;
    }

    GrowthRule needs(Stat stat, double amount) {
        needs.put(stat, amount);
        return this;
    }

    /** The race (or a later one in its line) it must have reached ("Kijin+"). */
    GrowthRule race(String id) {
        race = id.contains(":") ? id : "tensura:" + id;
        return this;
    }

    /** A skill it must hold mastered. */
    GrowthRule mastered(String id) {
        mastered = id.contains(":") ? id : "tensura:" + id;
        return this;
    }

    public String line() {
        return line;
    }

    public String skill() {
        return skill;
    }

    /** The skill's id without its namespace (the rule's config key). */
    public String key() {
        return skill.substring(skill.indexOf(':') + 1);
    }

    /** Default amounts, in the order they're shown. */
    public Map<Stat, Double> needs() {
        return Collections.unmodifiableMap(needs);
    }

    public @Nullable String race() {
        return race;
    }

    public @Nullable String mastered() {
        return mastered;
    }

    /**
     * How far along the stats are, 0..1: the least-complete need (a need of 0 counts as met). Gates (race, mastery)
     * aren't part of it.
     */
    public double fraction(ToDoubleFunction<Stat> have, ToDoubleFunction<Stat> need) {
        double least = 1;
        for (Stat s : needs.keySet()) {
            double n = need.applyAsDouble(s);
            if (n > 0) least = Math.min(least, Math.min(1, have.applyAsDouble(s) / n));
        }
        return least;
    }

    /** Every need met and both gates passed. */
    public boolean met(ToDoubleFunction<Stat> have, ToDoubleFunction<Stat> need, boolean raceReached, boolean masteredHeld) {
        return (race == null || raceReached) && (mastered == null || masteredHeld) && fraction(have, need) >= 1;
    }
}
