package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Command;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Duties;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Orders;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Roster;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Subordinates tab of the Character screen: every subordinate the player has (those away as last seen), and
 * whether the player can give Thought Communication's orders, with the player's own presets to give.
 */
public record RosterView(boolean thought, List<String> presets, int active, List<Row> rows, Optional<SubordinateView.Message> message) {
    /** {@code doing}: follow, stay, wander, guard or patrol; {@code stance}: its {@link Command} stance (both "" while away). */
    public record Row(String id, String name, Component kind, double ep, int preset, boolean here, String doing, String stance) {
        static final Codec<Row> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Row::id),
                Codec.STRING.fieldOf("name").forGetter(Row::name),
                ComponentSerialization.CODEC.fieldOf("kind").forGetter(Row::kind),
                Codec.DOUBLE.fieldOf("ep").forGetter(Row::ep),
                Codec.INT.fieldOf("preset").forGetter(Row::preset),
                Codec.BOOL.fieldOf("here").forGetter(Row::here),
                Codec.STRING.fieldOf("doing").forGetter(Row::doing),
                Codec.STRING.fieldOf("stance").forGetter(Row::stance)).apply(i, Row::new));
    }

    public static final Codec<RosterView> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.fieldOf("thought").forGetter(RosterView::thought),
            Codec.STRING.listOf().fieldOf("presets").forGetter(RosterView::presets),
            Codec.INT.fieldOf("active").forGetter(RosterView::active),
            Row.CODEC.listOf().fieldOf("rows").forGetter(RosterView::rows),
            SubordinateView.Message.CODEC.optionalFieldOf("message").forGetter(RosterView::message)).apply(i, RosterView::new));

    public RosterView withMessage(Optional<SubordinateView.Message> m) {
        return new RosterView(thought, presets, active, rows, m);
    }

    public static RosterView of(ServerPlayer player) {
        Roster roster = Roster.of(player.server);
        List<Row> rows = new ArrayList<>();
        for (Map.Entry<UUID, Roster.Entry> e : roster.of(player.getUUID())) {
            LivingEntity sub = Orders.find(player.server, e.getKey());
            if (sub != null && !player.getUUID().equals(TensuraBridge.owner(sub))) {
                roster.forget(e.getKey());                                  // released or taken since: no longer theirs
                continue;
            }
            Roster.Entry r = sub == null ? e.getValue() : roster.seen(sub, player.getUUID());
            rows.add(new Row(e.getKey().toString(), r.name(), sub != null ? SubordinateView.kind(sub) : kind(r), r.ep(), r.preset(), sub != null,
                    sub == null ? "" : Duties.doing(sub), sub == null ? "" : Command.ofStance(TensuraBridge.stance(sub)).id()));
        }
        return new RosterView(TensuraBridge.holdsLearned(player, TensuraBridge.THOUGHT_COMMUNICATION), TensuraBridge.presetNames(player),
                TensuraBridge.activePreset(player), rows, Optional.empty());
    }

    /** What an away subordinate was when last seen. */
    private static Component kind(Roster.Entry r) {
        ResourceLocation race = r.race().isEmpty() ? null : ResourceLocation.tryParse(r.race());
        if (race != null && TensuraBridge.raceExists(race)) return TensuraBridge.raceName(race);
        ResourceLocation type = ResourceLocation.tryParse(r.type());
        return type == null ? Component.literal(r.type())
                : BuiltInRegistries.ENTITY_TYPE.getOptional(type).map(t -> t.getDescription()).orElse(Component.literal(r.type()));
    }
}
