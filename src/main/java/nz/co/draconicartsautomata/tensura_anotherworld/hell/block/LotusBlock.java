package nz.co.draconicartsautomata.tensura_anotherworld.hell.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The red flower of the meadow under the white palace. It also takes root in the ash of the battlefield. */
public class LotusBlock extends FlowerBlock {
   public LotusBlock(Holder<MobEffect> stew, float seconds, Properties properties) {
      super(stew, seconds, properties);
   }

   @Override
   protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
      return super.mayPlaceOn(state, level, pos) || state.is(HellBlocks.DEMON_ASH.get());
   }
}
