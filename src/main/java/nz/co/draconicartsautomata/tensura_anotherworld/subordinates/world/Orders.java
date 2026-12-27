package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Command;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Presets;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;

/**
 * Thought Communication's two orders (the Subordinates tab): talk to one subordinate, or broadcast to all - each
 * switches to its preset matching the master's chosen one (same name, else same number). One that is away takes the
 * order when it's next about. Both also carry the {@link Command}s (follow, stay, guard, patrol, the stances), which only
 * reach those that are about.
 */
public final class Orders {
    private static final String P = "message.tensura_anotherworld.subordinates.";

    private Orders() {
    }

    /** A loaded subordinate by id, in any world. */
    public static @Nullable LivingEntity find(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity e = level.getEntity(id);
            if (e instanceof LivingEntity living && living.isAlive()) return living;
        }
        return null;
    }

    /** Mode 1: one subordinate switches to the preset matching the master's {@code preset}. */
    public static SubordinateActions.Result tell(ServerPlayer player, UUID sub, int preset) {
        if (!TensuraBridge.holdsLearned(player, TensuraBridge.THOUGHT_COMMUNICATION)) return SubordinateActions.Result.refused(P + "no_thought");
        if (preset < 0 || preset >= TensuraBridge.presetCount(player)) return SubordinateActions.Result.refused(P + "no_preset");
        Roster roster = Roster.of(player.server);
        Map.Entry<UUID, Roster.Entry> entry = roster.of(player.getUUID()).stream().filter(e -> e.getKey().equals(sub)).findFirst().orElse(null);
        if (entry == null) return SubordinateActions.Result.refused(P + "not_yours");
        String name = TensuraBridge.presetNames(player).get(preset);
        return order(player, roster, entry, name, preset)
                ? SubordinateActions.Result.ok(P + "told", entry.getValue().name(), name)
                : SubordinateActions.Result.refused(P + "no_match", entry.getValue().name(), name);
    }

    /** Mode 2: every subordinate switches to its preset matching the master's {@code preset}. */
    public static SubordinateActions.Result broadcast(ServerPlayer player, int preset) {
        if (!TensuraBridge.holdsLearned(player, TensuraBridge.THOUGHT_COMMUNICATION)) return SubordinateActions.Result.refused(P + "no_thought");
        if (preset < 0 || preset >= TensuraBridge.presetCount(player)) return SubordinateActions.Result.refused(P + "no_preset");
        Roster roster = Roster.of(player.server);
        String name = TensuraBridge.presetNames(player).get(preset);
        int n = 0;
        for (Map.Entry<UUID, Roster.Entry> e : roster.of(player.getUUID())) if (order(player, roster, e, name, preset)) n++;
        return SubordinateActions.Result.ok(P + "broadcast", name, n);
    }

    /** Tells one subordinate that is about to do {@code command} (its own screen's buttons, which need no skill). */
    public static SubordinateActions.Result command(ServerPlayer player, LivingEntity sub, Command command) {
        String name = TensuraBridge.name(sub);
        if (!(sub instanceof Mob mob)) return SubordinateActions.Result.refused(P + "cannot", name);
        Duties.Outcome outcome = Duties.order(player, mob, command);
        if (outcome == Duties.Outcome.DONE) Milestones.award(player, "subordinate/ordered");
        return switch (outcome) {
            case DONE -> command == Command.PATROL ? SubordinateActions.Result.ok(P + "do.patrol", name, Duties.duty(sub).spots().size())
                    : SubordinateActions.Result.ok(P + "do." + command.id(), name);
            case CANNOT -> SubordinateActions.Result.refused(P + "cannot", name);
            case CITIZEN -> SubordinateActions.Result.refused(P + "citizen", name);
            case FULL -> SubordinateActions.Result.refused(P + "patrol_full", name);
        };
    }

    /** The same by Thought Communication, to one ({@code id}) or, with none given, to all that are about. */
    public static SubordinateActions.Result command(ServerPlayer player, @Nullable UUID id, Command command) {
        if (!TensuraBridge.holdsLearned(player, TensuraBridge.THOUGHT_COMMUNICATION)) return SubordinateActions.Result.refused(P + "no_thought");
        int asked = 0, did = 0;
        for (Map.Entry<UUID, Roster.Entry> e : Roster.of(player.server).of(player.getUUID())) {
            if (id != null && !e.getKey().equals(id)) continue;
            LivingEntity sub = find(player.server, e.getKey());
            if (sub == null || !SubordinateActions.mine(player, sub)) continue;
            SubordinateActions.Result r = command(player, sub, command);
            if (id != null) return r;
            asked++;
            if (r.ok()) did++;
        }
        if (id != null) return SubordinateActions.Result.refused(P + "not_about");
        return asked == 0 ? SubordinateActions.Result.refused(P + "none_about") : SubordinateActions.Result.ok(P + "all_told", did, asked);
    }

    /** Switches one (or leaves it the order); false if it has no matching preset. */
    private static boolean order(ServerPlayer player, Roster roster, Map.Entry<UUID, Roster.Entry> entry, String name, int preset) {
        Milestones.award(player, "subordinate/ordered");
        LivingEntity sub = find(player.server, entry.getKey());
        if (sub == null) {
            roster.order(entry.getKey(), preset, name);              // away: matched when it's next about
            return true;
        }
        return switchTo(sub, name, preset);
    }

    /** Switches it to its preset matching the master's {@code name} / {@code preset}; false if none matches. */
    public static boolean switchTo(LivingEntity sub, String name, int preset) {
        int match = Presets.matching(name, preset, TensuraBridge.presetNames(sub));
        if (match < 0) return false;
        TensuraBridge.setActivePreset(sub, match);
        return true;
    }
}
