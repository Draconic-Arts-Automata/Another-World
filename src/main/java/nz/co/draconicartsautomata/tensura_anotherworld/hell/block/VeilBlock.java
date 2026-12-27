package nz.co.draconicartsautomata.tensura_anotherworld.hell.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The mountain that hides Blanc's domain. It looks like ash and slate from outside, but nobody can touch it, and whoever has
 * walked through it doesn't see it any more (VeilView). Maps and distant views, which ask without naming anybody, take it for
 * solid rock and so keep the secret.
 */
public class VeilBlock extends Block {
   public static final BooleanProperty UP = PipeBlock.UP;

   public VeilBlock(Properties properties) {
      super(properties);
      BlockState none = this.stateDefinition.any().setValue(UP, true);
      for (Direction side : Direction.Plane.HORIZONTAL) {
         none = none.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), false);
      }
      this.registerDefaultState(none);
   }

   @Override
   protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
      builder.add(UP, PipeBlock.NORTH, PipeBlock.EAST, PipeBlock.SOUTH, PipeBlock.WEST);
   }

   @Override
   protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return Shapes.empty();
   }

   @Override
   protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return context instanceof EntityCollisionContext one && one.getEntity() != null ? Shapes.empty() : Shapes.block();
   }

   @Override
   protected boolean isPathfindable(BlockState state, PathComputationType type) {
      return true;
   }

   @Override
   protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
      return Shapes.empty();
   }

   @Override
   protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
      return true;
   }

   @Override
   protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
      return 0;
   }

   @Override
   protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
      return 1.0F;
   }
}
