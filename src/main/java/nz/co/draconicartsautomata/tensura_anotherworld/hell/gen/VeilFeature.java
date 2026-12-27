package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import nz.co.draconicartsautomata.tensura_anotherworld.hell.block.HellBlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.block.VeilBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** One chunk of the false mountain over Blanc's domain, and the lotuses at its foot that give it away. */
public class VeilFeature extends Feature<NoneFeatureConfiguration> {
   private static final int BOTTOM = -54;
   /** How far out from the mountain lotuses still grow. */
   private static final double TRAIL = 150.0;

   public VeilFeature() {
      super(NoneFeatureConfiguration.CODEC);
   }

   @Override
   public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
      WorldGenLevel level = context.level();
      HellMap map = HellMap.of(level.getLevel().getChunkSource().randomState());
      ChunkPos chunk = new ChunkPos(context.origin());
      if (!map.nearVeil(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), TRAIL + 16.0)) {
         return false;
      }
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      BlockState veil = HellBlocks.VEIL.get().defaultBlockState();
      for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
         for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
            int high = map.veil(x, z);
            if (high == HellMap.OPEN) {
               continue;
            }
            int[] around = new int[4];
            int low = high;
            for (Direction side : Direction.Plane.HORIZONTAL) {
               int next = map.veil(x + side.getStepX(), z + side.getStepZ());
               around[side.get2DDataValue()] = next;
               low = Math.min(low, next == HellMap.OPEN ? BOTTOM : next + 1);
            }
            for (int y = high; y >= low; y--) {
               if (!level.getBlockState(pos.set(x, y, z)).canBeReplaced()) {
                  continue;
               }
               BlockState state = veil.setValue(VeilBlock.UP, y == high);
               for (Direction side : Direction.Plane.HORIZONTAL) {
                  int next = around[side.get2DDataValue()];
                  state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), next == HellMap.OPEN || next < y);
               }
               level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            }
         }
      }
      trail(level, map, chunk, context.random());
      return true;
   }

   /** Lotuses stray out of the mountain, thickest where the way leads in. */
   private static void trail(WorldGenLevel level, HellMap map, ChunkPos chunk, RandomSource random) {
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      BlockState lotus = HellBlocks.BLOOD_LOTUS.get().defaultBlockState();
      for (int i = 0; i < 40; i++) {
         int x = chunk.getMinBlockX() + random.nextInt(16);
         int z = chunk.getMinBlockZ() + random.nextInt(16);
         double out = map.beyondVeil(x, z);
         if (out <= 0.0 || out > TRAIL) {
            continue;
         }
         double near = 1.0 - out / TRAIL;
         boolean way = map.at(x, z).path() < 5.0;
         if (random.nextDouble() > (way ? 0.35 + 0.65 * near : 0.10 * near * near)) {
            continue;
         }
         pos.set(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z);
         if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).is(HellBlocks.DEMON_ASH.get())) {
            level.setBlock(pos, lotus, Block.UPDATE_CLIENTS);
         }
      }
   }
}
