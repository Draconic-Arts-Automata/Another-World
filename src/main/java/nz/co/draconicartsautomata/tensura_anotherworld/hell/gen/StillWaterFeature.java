package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import nz.co.draconicartsautomata.tensura_anotherworld.hell.block.HellBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * The shallow pools of Bleu's domain, one chunk at a time. A block of ground turns into water only where the ground on all
 * four sides reaches at least as high, so a pool never runs out, whatever the chunks around it do.
 */
public class StillWaterFeature extends Feature<NoneFeatureConfiguration> {
   private static final double SHORE = 0.0;
   private static final double DEEP = 0.3;

   public StillWaterFeature() {
      super(NoneFeatureConfiguration.CODEC);
   }

   @Override
   public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
      WorldGenLevel level = context.level();
      HellMap map = HellMap.of(level.getLevel().getChunkSource().randomState());
      ChunkPos chunk = new ChunkPos(context.origin());
      BlockState water = Blocks.WATER.defaultBlockState();
      BlockState bed = HellBlocks.RAIN_SHINGLE.get().defaultBlockState();
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
         for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
            int y = top(level, x, z);
            if (!pool(level, map, x, z, y, SHORE) || HellRealm.of(level.getBiome(pos.set(x, y, z))) != HellRealm.BLEU || !solid(level, pos, y, 4)) {
               continue;
            }
            boolean deep = map.wet(x, z, DEEP);
            for (Direction side : Direction.Plane.HORIZONTAL) {
               int nx = x + side.getStepX();
               int nz = z + side.getStepZ();
               deep &= top(level, nx, nz) == y && pool(level, map, nx, nz, y, SHORE) && !level.getBlockState(new BlockPos(nx, y - 1, nz)).isAir();
            }
            int floor = deep ? y - 2 : y - 1;
            for (int at = y; at > floor; at--) {
               level.setBlock(pos.setY(at), water, Block.UPDATE_CLIENTS);
            }
            level.setBlock(pos.setY(floor), bed, Block.UPDATE_CLIENTS);
         }
      }
      return true;
   }

   private static boolean pool(WorldGenLevel level, HellMap map, int x, int z, int y, double middle) {
      if (!map.wet(x, z, middle)) {
         return false;
      }
      for (Direction side : Direction.Plane.HORIZONTAL) {
         BlockPos next = new BlockPos(x + side.getStepX(), y, z + side.getStepZ());
         // the recorded height is now and then a block above the ground that is left, so the block itself has to be there too
         if (top(level, next.getX(), next.getZ()) < y || level.getBlockState(next).isAir()) {
            return false;
         }
      }
      return true;
   }

   /** The ground as the terrain left it; pools and growths don't change this. */
   private static int top(WorldGenLevel level, int x, int z) {
      return level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
   }

   private static boolean solid(WorldGenLevel level, BlockPos.MutableBlockPos pos, int y, int deep) {
      for (int at = y; at > y - deep; at--) {
         if (!level.getBlockState(pos.setY(at)).isSolid()) {
            return false;
         }
      }
      return true;
   }
}
