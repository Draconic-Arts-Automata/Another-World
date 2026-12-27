package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import io.github.manasmods.tensura.registry.block.TensuraBlocks;
import io.github.manasmods.tensura.registry.dimension.TensuraDimensions;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.labyrinth.ILabyrinth;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jetbrains.annotations.Nullable;

/** Tensura's spirit labyrinth: the circle people pray at for a spirit, and the trees that lead in and out of it. */
final class Labyrinth {
    /** The middle of the praying path, which Tensura builds at the same place in every world. */
    static final BlockPos PRAYING = new BlockPos(15, 90, 682);

    private Labyrinth() {
    }

    /** Its level, or null while Tensura is still building it. */
    @Nullable
    static ServerLevel level(MinecraftServer server) {
        ServerLevel level = server.getLevel(TensuraDimensions.LABYRINTH);
        ILabyrinth labyrinth = level == null ? null : TensuraStorages.getLabyrinthFrom(level);
        return labyrinth != null && labyrinth.isLoaded() ? level : null;
    }

    /** Firm ground before the portal of the tree around {@code middle}, or null if it has none. */
    @Nullable
    static BlockPos outside(ServerLevel level, BlockPos middle) {
        List<BlockPos> gate = gate(level, middle);
        if (gate.isEmpty()) {
            return null;
        }
        int floor = gate.stream().mapToInt(BlockPos::getY).min().orElseThrow();
        gate.removeIf(p -> p.getY() != floor);
        for (int d = 4; d <= 8; d++) {
            for (BlockPos p : gate) {
                for (Direction way : Direction.Plane.HORIZONTAL) {
                    BlockPos at = p.relative(way, d);
                    if (Ground.stands(level, at) && open(level, p, way, d)) {
                        return at;
                    }
                }
            }
        }
        return Ground.near(level, gate.getFirst().getCenter(), 3, 12);
    }

    private static boolean open(ServerLevel level, BlockPos from, Direction way, int far) {
        for (int i = 1; i < far; i++) {
            BlockPos p = from.relative(way, i).above();
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || isGate(level.getBlockState(p))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isGate(BlockState state) {
        return state.is(TensuraBlocks.LABYRINTH_PORTAL.get());
    }

    private static List<BlockPos> gate(ServerLevel level, BlockPos middle) {
        List<BlockPos> gate = new ArrayList<>();
        ChunkPos.rangeClosed(new ChunkPos(middle), 2).forEach(c -> {
            LevelChunk chunk = level.getChunkSource().getChunkNow(c.x, c.z);
            for (int i = 0; chunk != null && i < chunk.getSectionsCount(); i++) {
                LevelChunkSection section = chunk.getSection(i);
                if (!section.hasOnlyAir() && section.maybeHas(Labyrinth::isGate)) {
                    BlockPos corner = SectionPos.of(c, chunk.getSectionYFromSectionIndex(i)).origin();
                    BlockPos.betweenClosedStream(corner, corner.offset(15, 15, 15)).filter(p -> isGate(chunk.getBlockState(p)))
                        .forEach(p -> gate.add(p.immutable()));
                }
            }
        });
        return gate;
    }
}
