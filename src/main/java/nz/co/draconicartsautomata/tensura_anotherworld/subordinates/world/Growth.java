package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.SubordinatesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GrowthRule;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GrowthRules;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Stat;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How a subordinate learns ({@code docs/design/10-skills.md}, "Subordinate skills"): by growth - its tallied stats and
 * EP reach a rule of the general table or its race line's - and by Food Chain - a master holding Food Chain feeds the
 * listed skills it has down. Teaching is not a way: nothing else is handed over. Tensura's own gains (evolution,
 * naming, the festival) happen as Tensura has them.
 */
public final class Growth {
    /** A skill learned, and how ({@code growth} or {@code food_chain}). */
    public record Gain(String skill, String how) {
    }

    /** One rule toward a skill not yet held, and how far along it is. */
    public record Next(GrowthRule rule, double fraction, Map<Stat, double[]> needs, boolean raceReached, boolean masteredHeld) {
    }

    private Growth() {
    }

    public static double have(LivingEntity sub, Tally tally, Stat stat) {
        return stat == Stat.EP ? TensuraBridge.ep(sub) : tally.get(stat);
    }

    /**
     * Looks at every rule and Food Chain once: learns what's met. {@code owner} is the master if known and online (it
     * hears what was learned; Food Chain needs it).
     */
    public static List<Gain> check(LivingEntity sub, @Nullable ServerPlayer owner) {
        List<Gain> gains = new ArrayList<>();
        Tally tally = sub.getData(Subordinates.TALLY);
        String line = Lines.line(sub);
        Set<String> tried = new HashSet<>();
        for (GrowthRule r : GrowthRules.forLine(line)) {
            if (tried.contains(r.skill()) || TensuraBridge.holds(sub, r.skill())) continue;
            boolean race = r.race() == null || Lines.reached(sub, r.race());
            boolean mastered = r.mastered() == null || TensuraBridge.mastered(sub, r.mastered());
            if (!r.met(s -> have(sub, tally, s), s -> SubordinatesConfig.need(r, s), race, mastered)) continue;
            tried.add(r.skill());
            if (TensuraBridge.learn(sub, r.skill())) gains.add(new Gain(r.skill(), "growth"));
        }
        if (owner != null) gains.addAll(foodChain(sub, owner));
        if (owner != null) {
            for (Gain g : gains) {
                Milestones.award(owner, g.how().equals("food_chain") ? "subordinate/food_chain" : "subordinate/learned");
                owner.sendSystemMessage(Component.translatable("message.tensura_anotherworld.subordinates." + g.how(),
                        TensuraBridge.name(sub), TensuraBridge.skillChatName(g.skill())).withStyle(ChatFormatting.AQUA));
            }
        }
        return gains;
    }

    /** The master holds Food Chain: each listed skill it has (learned) is fed down to the subordinate. */
    private static List<Gain> foodChain(LivingEntity sub, ServerPlayer owner) {
        List<Gain> gains = new ArrayList<>();
        if (!holdsFoodChain(owner)) return gains;
        for (String skill : SubordinatesConfig.FOOD_CHAIN_SKILLS.get()) {
            if (TensuraBridge.holdsLearned(owner, skill) && TensuraBridge.learn(sub, skill)) gains.add(new Gain(skill, "food_chain"));
        }
        return gains;
    }

    public static boolean holdsFoodChain(LivingEntity master) {
        for (String s : SubordinatesConfig.FOOD_CHAIN_HOLDERS.get()) if (TensuraBridge.holds(master, s)) return true;
        return false;
    }

    /** The rules toward skills it doesn't hold, the nearest first (one per skill: the closest of its ways). */
    public static List<Next> next(LivingEntity sub) {
        Tally tally = sub.getData(Subordinates.TALLY);
        Map<String, Next> best = new LinkedHashMap<>();
        for (GrowthRule r : GrowthRules.forLine(Lines.line(sub))) {
            if (TensuraBridge.holds(sub, r.skill())) continue;
            Map<Stat, double[]> needs = new LinkedHashMap<>();
            for (Stat s : r.needs().keySet()) needs.put(s, new double[]{have(sub, tally, s), SubordinatesConfig.need(r, s)});
            boolean race = r.race() == null || Lines.reached(sub, r.race());
            boolean mastered = r.mastered() == null || TensuraBridge.mastered(sub, r.mastered());
            double f = r.fraction(s -> have(sub, tally, s), s -> SubordinatesConfig.need(r, s));
            Next n = new Next(r, f, needs, race, mastered);
            Next was = best.get(r.skill());
            if (was == null || rank(n) > rank(was)) best.put(r.skill(), n);
        }
        return best.values().stream().sorted(Comparator.comparingDouble(Growth::rank).reversed()).toList();
    }

    /** Progress for ordering: a rule held back by a gate (race, mastery) counts half (it can't give the skill yet). */
    private static double rank(Next n) {
        return n.raceReached() && n.masteredHeld() ? n.fraction() : n.fraction() / 2;
    }
}
