package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import java.util.Set;
import java.util.function.Supplier;
import com.google.common.base.Suppliers;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.block.HellBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Finds the surface of land that an earlier version made, so that new land can join it without a step. */
public final class OldGround {
   /** Floating isles hang above this height and are at most ISLE thick. */
   private static final int ISLES = 100;
   private static final int ISLE = 48;
   private static final Supplier<Set<Block>> GROUND = Suppliers.memoize(() -> Set.of(
      HellBlocks.DEMON_ASH.get(), HellBlocks.DEMON_SLATE.get(), HellBlocks.GILDED_SAND.get(), HellBlocks.GILDED_ROCK.get(),
      HellBlocks.MIRE_MOSS.get(), HellBlocks.NIHILITY.get(), HellBlocks.RAINSTONE.get(), HellBlocks.RAIN_SHINGLE.get(), Blocks.BLACKSTONE, Blocks.NETHERRACK, Blocks.SMOOTH_BASALT, Blocks.MUD,
      Blocks.MOSS_BLOCK, Blocks.GRASS_BLOCK, Blocks.SAND, Blocks.SANDSTONE, Blocks.RED_SAND, Blocks.RED_SANDSTONE, Blocks.SNOW_BLOCK,
      Blocks.PACKED_ICE, Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRAVEL
   ));

   private OldGround() {
   }

   public static boolean isHell(ChunkAccess chunk) {
      return HellRealm.of(chunk.getNoiseBiome(chunk.getPos().getMinBlockX() + 8 >> 2, 16, chunk.getPos().getMinBlockZ() + 8 >> 2)) != null;
   }

   /** X and z may be the world's or the chunk's own. */
   public static int height(ChunkAccess chunk, int x, int z) {
      BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, 0, z);
      int bottom = chunk.getMinBuildHeight();
      int y = Math.min(chunk.getHighestSectionPosition() + 15, chunk.getMaxBuildHeight() - 1);
      while (y > bottom) {
         if (GROUND.get().contains(chunk.getBlockState(at.setY(y)).getBlock())) {
            if (y <= ISLES) {
               return y;
            }
            int below = airBelow(chunk, at, y);
            if (below == y) {
               return y;
            }
            y = below;
         }
         y--;
      }
      return bottom;
   }

   /** The first air within an isle's thickness under a block, or the block itself where the ground goes on. */
   private static int airBelow(ChunkAccess chunk, BlockPos.MutableBlockPos at, int y) {
      for (int down = y - 1; down >= y - ISLE; down--) {
         BlockState state = chunk.getBlockState(at.setY(down));
         if (state.isAir()) {
            return down;
         }
      }
      return y;
   }
}
