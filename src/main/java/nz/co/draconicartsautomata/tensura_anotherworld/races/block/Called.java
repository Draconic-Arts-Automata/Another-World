package nz.co.draconicartsautomata.tensura_anotherworld.races.block;

import java.util.Comparator;
import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LordWatch;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.LordRecords;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/** The one being a block calls (an altar's lord, a cradle's dragon): who it is, whether it still is, and the rest after it is gone. */
final class Called {
    /** Keeps the place a missing one was last seen at loaded until the next looks. */
    private static final TicketType<ChunkPos> LOOK = TicketType.create("tensura_anotherworld:lord_look", Comparator.comparingLong(ChunkPos::toLong), 300);
    private final LordWatch watch = new LordWatch();
    private @Nullable UUID who;
    private long restUntil;

    /** Whether it is time to call another: none is about, and the {@code rest} (ticks) after the last is over. */
    boolean due(ServerLevel level, BlockPos pos, int rest) {
        if (who != null) {
            if (look(level, pos) != LordWatch.Verdict.GONE) return false;
            LordRecords.of(level.getServer()).forget(who);
            who = null;
            restUntil = level.getGameTime() + rest;                       // fallen (or gone for good)
        }
        return level.getGameTime() >= restUntil;
    }

    /** It came. */
    void is(ServerLevel level, BlockPos pos, @Nullable UUID called) {
        who = called;
        if (called != null) LordRecords.of(level.getServer()).put(called, level.dimension(), pos);
    }

    @Nullable
    UUID who() {
        return who;
    }

    /** Ticks until the next may come. */
    long restLeft(ServerLevel level) {
        return Math.max(0, restUntil - level.getGameTime());
    }

    /**
     * Looks for it: about, away (unloaded somewhere) or gone. The place it was last seen at is loaded for the look, so one
     * that vanished without falling doesn't keep the block waiting forever.
     */
    private LordWatch.Verdict look(ServerLevel level, BlockPos pos) {
        LordRecords records = LordRecords.of(level.getServer());
        for (ServerLevel l : level.getServer().getAllLevels()) {
            Entity found = l.getEntity(who);
            if (found == null) continue;
            if (found.isAlive()) records.put(who, l.dimension(), found.blockPosition());
            return watch.look(found.isAlive(), !found.isAlive(), true);
        }
        LordRecords.Seen seen = records.get(who);
        if (seen == null) {                                               // called before records were kept: last known here
            records.put(who, level.dimension(), pos);
            seen = records.get(who);
        }
        ServerLevel there = level.getServer().getLevel(seen.dimension());
        if (seen.fallen() || there == null) return watch.look(false, true, false);
        ChunkPos at = new ChunkPos(seen.pos());
        there.getChunkSource().addRegionTicket(LOOK, at, 2, at);
        boolean loaded = ChunkPos.rangeClosed(at, 1).allMatch(c -> there.areEntitiesLoaded(c.toLong()));
        return watch.look(false, false, loaded);
    }

    void save(CompoundTag tag) {
        if (who != null) tag.putUUID("Lord", who);
        tag.putLong("RestUntil", restUntil);
    }

    void load(CompoundTag tag) {
        who = tag.hasUUID("Lord") ? tag.getUUID("Lord") : null;
        restUntil = tag.getLong("RestUntil");
    }
}
