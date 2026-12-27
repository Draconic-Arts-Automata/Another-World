package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.Rebirth;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.RebirthConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.core.Grade;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.core.Ladder;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.world.Soul;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.world.SoulActions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Everything the Soul tab shows, built on the server for its player. */
public record SoulView(int grade, double bonus, int locks, List<SkillRow> skills, Optional<Next> next, Optional<Message> message) {

    /** A learned (or locked but since forgotten) skill. */
    public record SkillRow(String id, Component name, boolean locked, boolean learned) {
        static final Codec<SkillRow> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(SkillRow::id),
                ComponentSerialization.CODEC.fieldOf("name").forGetter(SkillRow::name),
                Codec.BOOL.fieldOf("locked").forGetter(SkillRow::locked),
                Codec.BOOL.fieldOf("learned").forGetter(SkillRow::learned)).apply(i, SkillRow::new));
    }

    public record Kill(String entity, int have, int need) {
        static final Codec<Kill> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("entity").forGetter(Kill::entity),
                Codec.INT.fieldOf("have").forGetter(Kill::have),
                Codec.INT.fieldOf("need").forGetter(Kill::need)).apply(i, Kill::new));
    }

    /** The next grade and how far this life is from it. */
    public record Next(int grade, double ep, double minEp, List<Kill> kills, boolean ready) {
        static final Codec<Next> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("grade").forGetter(Next::grade),
                Codec.DOUBLE.fieldOf("ep").forGetter(Next::ep),
                Codec.DOUBLE.fieldOf("min_ep").forGetter(Next::minEp),
                Kill.CODEC.listOf().fieldOf("kills").forGetter(Next::kills),
                Codec.BOOL.fieldOf("ready").forGetter(Next::ready)).apply(i, Next::new));
    }

    public record Message(boolean ok, String key, List<String> args) {
        static final Codec<Message> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("ok").forGetter(Message::ok),
                Codec.STRING.fieldOf("key").forGetter(Message::key),
                Codec.STRING.listOf().fieldOf("args").forGetter(Message::args)).apply(i, Message::new));

        public static Message of(SoulActions.Result result) {
            return new Message(result.ok(), result.key(), result.args());
        }
    }

    public static final Codec<SoulView> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("grade").forGetter(SoulView::grade),
            Codec.DOUBLE.fieldOf("bonus").forGetter(SoulView::bonus),
            Codec.INT.fieldOf("locks").forGetter(SoulView::locks),
            SkillRow.CODEC.listOf().fieldOf("skills").forGetter(SoulView::skills),
            Next.CODEC.optionalFieldOf("next").forGetter(SoulView::next),
            Message.CODEC.optionalFieldOf("message").forGetter(SoulView::message)).apply(i, SoulView::new));

    public SoulView withMessage(Optional<Message> message) {
        return new SoulView(grade, bonus, locks, skills, next, message);
    }

    public static SoulView of(ServerPlayer player) {
        Soul soul = player.getData(Rebirth.SOUL);
        Ladder ladder = Rebirth.ladder();
        Map<String, Component> learned = TensuraBridge.skillNames(player);
        List<SkillRow> skills = new ArrayList<>();
        learned.forEach((id, name) -> skills.add(new SkillRow(id, name, soul.locked().contains(id), true)));
        soul.locked().stream().filter(id -> !learned.containsKey(id))
                .forEach(id -> skills.add(new SkillRow(id, TensuraBridge.skillName(id), true, false)));
        int locked = (int) soul.locked().stream().filter(learned::containsKey).count();
        Optional<Next> next = ladder.next(soul.grade()).map(g -> next(player, g, locked));
        return new SoulView(soul.grade(), ladder.bonus(soul.grade()), ladder.locks(soul.grade()), skills, next, Optional.empty());
    }

    /** The next grade's needs; the EP shown includes what the locked skills add. */
    private static Next next(ServerPlayer player, Grade grade, int locked) {
        double ep = TensuraBridge.maxEp(player), share = RebirthConfig.KEEP_COST.get();
        Map<String, Integer> have = SoulActions.kills(player, grade);
        List<Kill> kills = grade.kills().entrySet().stream()
                .map(e -> new Kill(e.getKey(), have.getOrDefault(e.getKey(), 0), e.getValue())).toList();
        return new Next(grade.grade(), ep, grade.minEp(locked, share), kills, Ladder.missing(grade, ep, have, locked, share).isEmpty());
    }
}
