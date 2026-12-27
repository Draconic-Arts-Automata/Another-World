package nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate;

import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.UltimatePath;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.UltimatePath.Kind;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.UltimatePath.Need;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Unlocks.Occasion;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Unlocks.Term;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The terms of {@link Unlocks} as a player stands to them: every ultimate not yet held, what it asks and what is met. */
public final class Paths {
    private static final String K = "screen.tensura_anotherworld.paths.";

    private Paths() {
    }

    public static List<UltimatePath> of(ServerPlayer player) {
        List<UltimatePath> out = new ArrayList<>();
        for (Term t : Unlocks.terms()) {
            ManasSkill ultimate = skill(Skills.MOD_ID + ":" + t.ultimate);
            if (ultimate == null || held(player, ultimate).isPresent()) continue;
            out.add(new UltimatePath(t.ultimate, name(ultimate), description(ultimate), needs(player, t), notes(player, t)));
        }
        return UltimatePath.oneEach(UltimatePath.sorted(out), Paths::otherWay);
    }

    /** A second way to the same ultimate, in one line under the nearer one. */
    private static Component otherWay(UltimatePath path) {
        MutableComponent all = Component.empty();
        for (int i = 0; i < path.needs().size(); i++) {
            if (i > 0) all.append("; ");
            all.append(path.needs().get(i).label());
        }
        return Component.translatable(K + "other_way", all);
    }

    public static int held(ServerPlayer player) {
        return (int) SkillAPI.getSkillsFrom(player).getLearnedSkills().stream().filter(i -> i.getSkill() instanceof UltimateSkill).count();
    }

    private static List<Need> needs(ServerPlayer player, Term t) {
        List<Need> out = new ArrayList<>();
        for (String s : t.from) out.add(skillNeed(player, s, t.mastered));
        for (String s : t.needs) out.add(skillNeed(player, s, t.mastered));
        Optional<ManasRaceInstance> race = RaceAPI.getRaceFrom(player).getRace();
        if (!t.races.isEmpty()) {
            MutableComponent names = Component.empty();
            for (int i = 0; i < t.races.size(); i++) {
                if (i > 0) names.append(Component.translatable(K + "or"));
                ManasRace r = RaceAPI.getRaceRegistry().get(ResourceLocation.parse(t.races.get(i)));
                names.append(r == null || r.getName() == null ? Component.literal(t.races.get(i)) : r.getName());
            }
            out.add(Need.yes(Kind.OWN, Component.translatable(K + "race", names), race.isPresent() && t.races.contains(race.get().getRaceId().toString())));
        }
        if (t.raceTag != null) {
            out.add(Need.yes(Kind.OWN, Component.translatable(K + "race", Component.translatable(K + "race." + t.raceTag.location().getPath())),
                    race.isPresent() && race.get().is(t.raceTag)));
        }
        if (t.ep > 0) out.add(new Need(Kind.EP, Component.translatable(K + "ep"), EnergyHelper.getBaseMaxEP(player), t.ep));
        // growth comes by itself once the rest is met; anything else waits for its moment
        if (t.when.contains(Occasion.AWAKENING)) out.add(Need.yes(Kind.MOMENT, Component.translatable(K + "moment.awakening"), false));
        else if (t.when.contains(Occasion.HERO)) out.add(Need.yes(Kind.MOMENT, Component.translatable(K + "moment.hero"), false));
        return out;
    }

    private static Need skillNeed(ServerPlayer player, String id, boolean mastered) {
        ManasSkill s = skill(id);
        Component name = s == null ? Component.literal(id) : name(s);
        Optional<ManasSkillInstance> held = s == null ? Optional.empty() : held(player, s);
        if (!mastered) return Need.yes(Kind.OWN, Component.translatable(K + "skill", name), held.filter(i -> i.getMastery() >= 0).isPresent());
        double most = s == null ? 100 : Math.max(2, s.getMaxMastery());
        double have = held.map(i -> i.isMastered(player) ? most : Math.min(most - 1, Math.max(0.01, i.getMastery()))).orElse(0.0);
        return new Need(Kind.OWN, Component.translatable(K + "mastered", name), have, most);
    }

    private static List<Component> notes(ServerPlayer player, Term t) {
        List<Component> out = new ArrayList<>();
        for (String s : t.from) if (skill(s) != null) out.add(Component.translatable(K + "consumed", name(skill(s))));
        for (String s : t.also) if (skill(s) != null) out.add(Component.translatable(K + "also", name(skill(s))));
        if (t.group != null) out.add(Component.translatable(K + "group." + t.group));
        if (t.when.contains(Occasion.GROWTH)) {
            out.add(Component.translatable(K + "growth"));
        } else {
            IExistence e = TensuraStorages.getExistenceFrom(player);
            if (e != null && (e.isTrueHero() || e.isTrueDemonLord())) out.add(Component.translatable(K + "awakened"));
        }
        return out;
    }

    private static ManasSkill skill(String id) {
        return SkillAPI.getSkillRegistry().get(ResourceLocation.parse(id));
    }

    private static Optional<ManasSkillInstance> held(ServerPlayer player, ManasSkill s) {
        return SkillAPI.getSkillsFrom(player).getSkill(s);
    }

    private static Component name(ManasSkill s) {
        Component name = s.getName();
        return name == null ? Component.literal(String.valueOf(s.getRegistryName())) : name;
    }

    private static Component description(ManasSkill s) {
        Component text = s.getSkillDescription();
        return text == null ? Component.empty() : text;
    }
}
