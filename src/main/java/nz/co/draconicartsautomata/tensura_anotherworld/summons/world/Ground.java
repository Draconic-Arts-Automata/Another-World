package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Finds somewhere to stand near a place, in the open or under a roof. */
final class Ground {
    private static final int TRIES = 48;
    private static final int UP = 6;
    private static final int DOWN = 12;

    private Ground() {
    }

    /** A free spot between {@code least} and {@code most} blocks away with firm ground, or null. Loads nothing. */
    @Nullable
    static BlockPos near(ServerLevel level, Vec3 around, double least, double most) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < TRIES; i++) {
            double turn = random.nextDouble() * Math.PI * 2;
            double far = least + random.nextDouble() * (most - least);
            BlockPos from = BlockPos.containing(around.x + Math.cos(turn) * far, around.y, around.z + Math.sin(turn) * far);
            BlockPos found = level.isLoaded(from) ? column(level, from) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** The same, but outdoors and on the ground: no roof, no treetop, no room. Falls back to {@link #near}. */
    @Nullable
    static BlockPos open(ServerLevel level, Vec3 around, double least, double most) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < TRIES; i++) {
            double turn = random.nextDouble() * Math.PI * 2;
            double far = least + random.nextDouble() * (most - least);
            BlockPos from = BlockPos.containing(around.x + Math.cos(turn) * far, around.y, around.z + Math.sin(turn) * far);
            if (level.isLoaded(from)) {
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, from);
                if (natural(level.getBlockState(top.below())) && stands(level, top)) {
                    return top;
                }
            }
        }
        return near(level, around, least, most);
    }

    private static boolean natural(BlockState ground) {
        return ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(BlockTags.BASE_STONE_OVERWORLD) || ground.is(BlockTags.SNOW)
            || ground.is(BlockTags.TERRACOTTA) || ground.is(Blocks.DIRT_PATH) || ground.is(Blocks.GRAVEL);
    }

    /** The standing place in this column closest to its height, within reach. */
    @Nullable
    static BlockPos column(ServerLevel level, BlockPos from) {
        for (int d = 0; d <= DOWN; d++) {
            if (stands(level, from.below(d))) {
                return from.below(d);
            }
            if (d <= UP && stands(level, from.above(d))) {
                return from.above(d);
            }
        }
        return null;
    }

    static boolean stands(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
            && free(level, pos) && free(level, pos.above());
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).isEmpty() && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }
}
