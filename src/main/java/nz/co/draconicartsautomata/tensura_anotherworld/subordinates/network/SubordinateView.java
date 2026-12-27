package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Command;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Stat;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Appetite;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Duties;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Gifts;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Growth;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Lines;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.SubordinateActions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Everything a subordinate's Skills tab shows, built on the server for its master; {@code meal}: its appetite (hungry,
 * the last thing it ate, how long ago); {@code doing}: its orders; {@code giving}: the skills its master could give it.
 */
public record SubordinateView(String id, String name, Component race, String line, double ep, int active, List<Preset> presets,
                              List<SkillRow> skills, List<NextRow> next, boolean foodChain, Meal meal, Doing doing, Giving giving, Optional<Message> message) {
    /** Rows of "next skills" sent (the nearest first). */
    private static final int NEXT_ROWS = 6;

    public record Slot(String skill, Component name, int mode, Component modeName) {
        static final Codec<Slot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("skill").forGetter(Slot::skill),
                ComponentSerialization.CODEC.fieldOf("name").forGetter(Slot::name),
                Codec.INT.fieldOf("mode").forGetter(Slot::mode),
                ComponentSerialization.CODEC.fieldOf("mode_name").forGetter(Slot::modeName)).apply(i, Slot::new));

        public boolean empty() {
            return skill.isEmpty();
        }
    }

    public record Preset(String name, List<Slot> slots) {
        static final Codec<Preset> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Preset::name),
                Slot.CODEC.listOf().fieldOf("slots").forGetter(Preset::slots)).apply(i, Preset::new));
    }

    /** A learned skill: mastery (below 0 while still learning), whether it toggles and is on. */
    public record SkillRow(String id, Component name, double mastery, int maxMastery, boolean toggleable, boolean on, boolean learning) {
        static final Codec<SkillRow> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(SkillRow::id),
                ComponentSerialization.CODEC.fieldOf("name").forGetter(SkillRow::name),
                Codec.DOUBLE.fieldOf("mastery").forGetter(SkillRow::mastery),
                Codec.INT.fieldOf("max_mastery").forGetter(SkillRow::maxMastery),
                Codec.BOOL.fieldOf("toggleable").forGetter(SkillRow::toggleable),
                Codec.BOOL.fieldOf("on").forGetter(SkillRow::on),
                Codec.BOOL.fieldOf("learning").forGetter(SkillRow::learning)).apply(i, SkillRow::new));
    }

    public record Need(String stat, double have, double need) {
        static final Codec<Need> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("stat").forGetter(Need::stat),
                Codec.DOUBLE.fieldOf("have").forGetter(Need::have),
                Codec.DOUBLE.fieldOf("need").forGetter(Need::need)).apply(i, Need::new));
    }

    /** A growth skill not yet held: how far along, each stat it needs, and a gate (race reached, skill mastered) if it has one. */
    public record NextRow(String skill, Component name, double fraction, List<Need> needs, Optional<Component> gate, boolean gateMet) {
        static final Codec<NextRow> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("skill").forGetter(NextRow::skill),
                ComponentSerialization.CODEC.fieldOf("name").forGetter(NextRow::name),
                Codec.DOUBLE.fieldOf("fraction").forGetter(NextRow::fraction),
                Need.CODEC.listOf().fieldOf("needs").forGetter(NextRow::needs),
                ComponentSerialization.CODEC.optionalFieldOf("gate").forGetter(NextRow::gate),
                Codec.BOOL.fieldOf("gate_met").forGetter(NextRow::gateMet)).apply(i, NextRow::new));
    }

    /** Its appetite: hungry now; the last thing it ate (item id, "" for nothing yet) and the ticks since its last full meal (-1: none yet). */
    public record Meal(boolean hungry, String food, long since) {
        static final Codec<Meal> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("hungry").forGetter(Meal::hungry),
                Codec.STRING.fieldOf("food").forGetter(Meal::food),
                Codec.LONG.fieldOf("since").forGetter(Meal::since)).apply(i, Meal::new));

        static Meal of(LivingEntity sub) {
            long now = sub.level().getGameTime();
            Appetite.State s = Appetite.state(sub);
            return new Meal(Appetite.hungry(sub, now), s.food(), !s.seen() ? -1 : Math.max(0, now - s.lastMeal()));
        }
    }

    /** What it is told to do: {@code doing} (follow, stay, wander, guard, patrol), a patrol's stops (else 0), its {@link Command} stance. */
    public record Doing(String doing, int stops, String stance) {
        static final Codec<Doing> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("doing").forGetter(Doing::doing),
                Codec.INT.fieldOf("stops").forGetter(Doing::stops),
                Codec.STRING.fieldOf("stance").forGetter(Doing::stance)).apply(i, Doing::new));

        static Doing of(LivingEntity sub) {
            String doing = Duties.doing(sub);
            return new Doing(doing, doing.equals("patrol") ? Duties.duty(sub).spots().size() : 0, Command.ofStance(TensuraBridge.stance(sub)).id());
        }
    }

    /** A skill the master could give it: the magicules it costs, and what stands in the way ("" if nothing; the EP it lacks if that is it). */
    public record GiftRow(String id, Component name, double cost, String refusal, double needed) {
        static final Codec<GiftRow> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(GiftRow::id),
                ComponentSerialization.CODEC.fieldOf("name").forGetter(GiftRow::name),
                Codec.DOUBLE.fieldOf("cost").forGetter(GiftRow::cost),
                Codec.STRING.fieldOf("refusal").forGetter(GiftRow::refusal),
                Codec.DOUBLE.fieldOf("needed").forGetter(GiftRow::needed)).apply(i, GiftRow::new));
    }

    /** The gifts it has had, of how many, and what else it could be given. */
    public record Giving(int given, int most, List<GiftRow> offers) {
        static final Codec<Giving> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("given").forGetter(Giving::given),
                Codec.INT.fieldOf("most").forGetter(Giving::most),
                GiftRow.CODEC.listOf().fieldOf("offers").forGetter(Giving::offers)).apply(i, Giving::new));

        static Giving of(ServerPlayer master, LivingEntity sub) {
            return new Giving(Gifts.given(sub), Gifts.most(master), Gifts.offers(master, sub).stream()
                    .map(o -> new GiftRow(o.skill(), o.name(), o.cost(), o.refusal() == null ? "" : o.refusal().id(), o.needed())).toList());
        }
    }

    public record Message(boolean ok, String key, List<String> args) {
        static final Codec<Message> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("ok").forGetter(Message::ok),
                Codec.STRING.fieldOf("key").forGetter(Message::key),
                Codec.STRING.listOf().fieldOf("args").forGetter(Message::args)).apply(i, Message::new));

        public static Message of(SubordinateActions.Result r) {
            return new Message(r.ok(), r.key(), r.args());
        }
    }

    public static final Codec<SubordinateView> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(SubordinateView::id),
            Codec.STRING.fieldOf("name").forGetter(SubordinateView::name),
            ComponentSerialization.CODEC.fieldOf("race").forGetter(SubordinateView::race),
            Codec.STRING.fieldOf("line").forGetter(SubordinateView::line),
            Codec.DOUBLE.fieldOf("ep").forGetter(SubordinateView::ep),
            Codec.INT.fieldOf("active_preset").forGetter(SubordinateView::active),
            Preset.CODEC.listOf().fieldOf("presets").forGetter(SubordinateView::presets),
            SkillRow.CODEC.listOf().fieldOf("skills").forGetter(SubordinateView::skills),
            NextRow.CODEC.listOf().fieldOf("next").forGetter(SubordinateView::next),
            Codec.BOOL.fieldOf("food_chain").forGetter(SubordinateView::foodChain),
            Meal.CODEC.fieldOf("meal").forGetter(SubordinateView::meal),
            Doing.CODEC.fieldOf("doing").forGetter(SubordinateView::doing),
            Giving.CODEC.fieldOf("giving").forGetter(SubordinateView::giving),
            Message.CODEC.optionalFieldOf("message").forGetter(SubordinateView::message)).apply(i, SubordinateView::new));

    public SubordinateView withMessage(Optional<Message> m) {
        return new SubordinateView(id, name, race, line, ep, active, presets, skills, next, foodChain, meal, doing, giving, m);
    }

    /** What {@code sub} is: its race, else its kind. */
    static Component kind(LivingEntity sub) {
        return Lines.race(sub).map(TensuraBridge::raceName).orElse(sub.getType().getDescription());
    }

    public static SubordinateView of(ServerPlayer master, LivingEntity sub) {
        List<Preset> presets = new ArrayList<>();
        List<String> names = TensuraBridge.presetNames(sub);
        for (int p = 0; p < names.size(); p++) {
            List<Slot> slots = new ArrayList<>();
            for (TensuraBridge.Slot s : TensuraBridge.slots(sub, p)) {
                slots.add(s.empty() ? new Slot("", Component.empty(), 0, Component.empty())
                        : new Slot(s.skill(), TensuraBridge.skillName(s.skill()), s.mode(), TensuraBridge.modeName(sub, s.skill(), s.mode())));
            }
            presets.add(new Preset(names.get(p), slots));
        }
        List<SkillRow> skills = TensuraBridge.skills(sub).stream()
                .sorted(Comparator.comparing((TensuraBridge.SkillInfo s) -> s.name().getString()))
                .map(s -> new SkillRow(s.id(), s.name(), s.mastery(), s.maxMastery(), s.toggleable(), s.toggled(), s.learning())).toList();
        List<NextRow> next = new ArrayList<>();
        for (Growth.Next n : Growth.next(sub)) {
            if (next.size() >= NEXT_ROWS) break;
            List<Need> needs = new ArrayList<>();
            for (Map.Entry<Stat, double[]> e : n.needs().entrySet()) needs.add(new Need(e.getKey().id(), e.getValue()[0], e.getValue()[1]));
            Optional<Component> gate = Optional.empty();
            if (n.rule().race() != null && n.rule().mastered() != null) {
                gate = Optional.of(Component.translatable("screen.tensura_anotherworld.subordinates.gate.both",
                        TensuraBridge.raceName(ResourceLocation.parse(n.rule().race())), TensuraBridge.skillName(n.rule().mastered())));
            } else if (n.rule().race() != null) {
                gate = Optional.of(Component.translatable("screen.tensura_anotherworld.subordinates.gate.race",
                        TensuraBridge.raceName(ResourceLocation.parse(n.rule().race()))));
            } else if (n.rule().mastered() != null) {
                gate = Optional.of(Component.translatable("screen.tensura_anotherworld.subordinates.gate.mastered", TensuraBridge.skillName(n.rule().mastered())));
            }
            next.add(new NextRow(n.rule().skill(), TensuraBridge.skillName(n.rule().skill()), n.fraction(), needs, gate, n.raceReached() && n.masteredHeld()));
        }
        String line = Lines.line(sub);
        return new SubordinateView(sub.getUUID().toString(), TensuraBridge.name(sub), kind(sub), line == null ? "" : line, TensuraBridge.ep(sub),
                TensuraBridge.activePreset(sub), presets, skills, next, Growth.holdsFoodChain(master), Meal.of(sub), Doing.of(sub), Giving.of(master, sub), Optional.empty());
    }
}
