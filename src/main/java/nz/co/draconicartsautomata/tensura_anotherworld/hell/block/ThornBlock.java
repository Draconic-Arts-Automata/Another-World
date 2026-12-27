package nz.co.draconicartsautomata.tensura_anotherworld.hell.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A tuft of black thorns: it grows on any solid face, slows whoever pushes through and scratches them. */
public class ThornBlock extends Block {
   private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0);

   public ThornBlock(Properties properties) {
      super(properties);
   }

   @Override
   protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return SHAPE;
   }

   @Override
   protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
      for (Direction side : Direction.values()) {
         if (level.getBlockState(pos.relative(side)).isFaceSturdy(level, pos.relative(side), side.getOpposite())) {
            return true;
         }
      }
      return false;
   }

   @Override
   protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
      return this.canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
   }

   @Override
   protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
      if (entity instanceof LivingEntity) {
         entity.makeStuckInBlock(state, new Vec3(0.75, 0.85, 0.75));
         boolean moved = entity.xOld != entity.getX() || entity.zOld != entity.getZ();
         if (!level.isClientSide && moved && !entity.isSteppingCarefully() && level.getGameTime() % 10L == 0L) {
            entity.hurt(level.damageSources().sweetBerryBush(), 1.0F);
         }
      }
   }
}
