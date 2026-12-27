package nz.co.draconicartsautomata.tensura_anotherworld.hell.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The nihility at the bottom of the Abyss: things that fall in are gone, the living are eaten away fast. */
public class NihilityBlock extends Block {
   public NihilityBlock(Properties properties) {
      super(properties);
   }

   @Override
   protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
      entity.makeStuckInBlock(state, new Vec3(0.5, 0.25, 0.5));
      entity.resetFallDistance();
      if (level.isClientSide) {
         return;
      }
      if (!(entity instanceof LivingEntity living)) {
         entity.hurt(level.damageSources().fellOutOfWorld(), 20.0F);
      } else if (level.getGameTime() % 20L == 0L) {
         living.hurt(level.damageSources().fellOutOfWorld(), Math.max(4.0F, living.getMaxHealth() * 0.1F));
      }
   }

   @Override
   protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
      return false;
   }

   @Override
   public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
      if (random.nextInt(6) == 0 && level.isEmptyBlock(pos.above())) {
         level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(), 0.0, 0.06, 0.0);
      }
   }
}
