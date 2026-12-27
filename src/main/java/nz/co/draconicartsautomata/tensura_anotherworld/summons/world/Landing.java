package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/** Loads the land somebody is called to, without holding the server up, and picks where in it they arrive. */
final class Landing {
    private static final TicketType<UUID> TICKET = TicketType.create("tensura_anotherworld_landing", UUID::compareTo);
    private static final int PATIENCE = 20 * 120;

    private final ServerLevel level;
    private final UUID id = UUID.randomUUID();
    private final List<ChunkPos> held = new ArrayList<>();
    private final Supplier<BlockPos> spot;
    private int age;
    private boolean failed;
    @Nullable
    private BlockPos found;

    /** @param reach chunks to load on each side of {@code middle}
     *  @param spot picks the place once they are there; null when there is none */
    private Landing(ServerLevel level, BlockPos middle, int reach, Supplier<BlockPos> spot) {
        this.level = level;
        this.spot = spot;
        ChunkPos.rangeClosed(new ChunkPos(middle), reach).forEach(chunk -> {
            held.add(chunk);
            level.getChunkSource().addRegionTicket(TICKET, chunk, 0, id);
        });
    }

    static Landing at(ServerLevel over, Places.Sort sort, Places.Place place) {
        return new Landing(over, place.middle(), 2, () -> sort == Places.Sort.ENTRANCE ? Labyrinth.outside(over, place.middle())
            : Ground.open(over, place.middle().getCenter(), 2, 24));
    }

    static Landing in(ServerLevel labyrinth) {
        return new Landing(labyrinth, Labyrinth.PRAYING, 1, () -> Ground.near(labyrinth, Labyrinth.PRAYING.getBottomCenter(), 0, 3));
    }

    ServerLevel level() {
        return level;
    }

    boolean failed() {
        return failed;
    }

    /** Called each tick; the place once it and the land around it are there. */
    @Nullable
    BlockPos look() {
        if (found == null && !failed) {
            failed = ++age > PATIENCE;
            if (held.stream().allMatch(c -> level.getChunkSource().getChunkNow(c.x, c.z) != null)) {
                found = spot.get();
                failed = found == null;
            }
        }
        return found;
    }

    void release() {
        held.forEach(chunk -> level.getChunkSource().removeRegionTicket(TICKET, chunk, 0, id));
        held.clear();
    }
}
