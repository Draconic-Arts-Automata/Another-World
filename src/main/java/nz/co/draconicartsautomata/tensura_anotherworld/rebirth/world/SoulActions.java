package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.world;

import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.Rebirth;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.RebirthConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.core.Grade;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.core.Ladder;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.tensura.TensuraBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** What a player can do with their soul, shared by the Soul tab and the commands. */
public final class SoulActions {
    /** An action's outcome: a translation key and its arguments; {@code ok} false = refused. */
    public record Result(boolean ok, String key, List<String> args) {
        static Result ok(String key, Object... args) {
            return new Result(true, key, Arrays.stream(args).map(String::valueOf).toList());
        }

        static Result refused(String key, Object... args) {
            return new Result(false, key, Arrays.stream(args).map(String::valueOf).toList());
        }
    }

    private SoulActions() {
    }

    /** Kills this life of each entity a grade asks for (vanilla statistics, reset by Tensura's reset). */
    public static Map<String, Integer> kills(ServerPlayer player, Grade grade) {
        Map<String, Integer> kills = new HashMap<>();
        for (String id : grade.kills().keySet()) {
            Optional<EntityType<?>> type = EntityType.byString(id);
            kills.put(id, type.map(t -> player.getStats().getValue(Stats.ENTITY_KILLED.get(t))).orElse(0));
        }
        return kills;
    }

    public static Result lock(ServerPlayer player, String skill) {
        Soul soul = player.getData(Rebirth.SOUL);
        if (!TensuraBridge.skills(player).contains(skill)) return Result.refused("message.tensura_anotherworld.not_learned", skill);
        int locks = Rebirth.ladder().locks(soul.grade());
        if (!soul.locked().contains(skill) && soul.locked().size() >= locks) return Result.refused("message.tensura_anotherworld.no_locks", locks);
        player.setData(Rebirth.SOUL, soul.lock(skill));
        return Result.ok("message.tensura_anotherworld.locked", skill);
    }

    public static Result unlock(ServerPlayer player, String skill) {
        player.setData(Rebirth.SOUL, player.getData(Rebirth.SOUL).unlock(skill));
        return Result.ok("message.tensura_anotherworld.unlocked", skill);
    }

    /** Reincarnates into the next grade if this life has met its requirements. */
    public static Result ascend(ServerPlayer player) {
        Soul soul = player.getData(Rebirth.SOUL);
        Optional<Grade> next = Rebirth.ladder().next(soul.grade());
        if (next.isEmpty()) return Result.refused("message.tensura_anotherworld.top");
        List<String> kept = soul.locked().stream().filter(TensuraBridge.skills(player)::contains).toList();
        List<String> missing = Ladder.missing(next.get(), TensuraBridge.maxEp(player), kills(player, next.get()), kept.size(), RebirthConfig.KEEP_COST.get());
        if (!missing.isEmpty()) return Result.refused("message.tensura_anotherworld.needs", next.get().grade(), String.join("; ", missing));
        List<CompoundTag> saved = TensuraBridge.snapshot(player, kept);
        TensuraBridge.resetEverything(player);
        TensuraBridge.restore(player, saved);
        Soul after = new Soul(next.get().grade(), kept);
        player.setData(Rebirth.SOUL, after);
        Rebirth.refresh(player);
        return Result.ok("message.tensura_anotherworld.ascended", after.grade(), kept.size());
    }
}
