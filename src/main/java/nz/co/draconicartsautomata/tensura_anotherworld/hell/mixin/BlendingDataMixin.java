package nz.co.draconicartsautomata.tensura_anotherworld.hell.mixin;

import nz.co.draconicartsautomata.tensura_anotherworld.hell.gen.OldGround;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.blending.BlendingData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * New land is made to meet older land at its surface, but vanilla only knows that surface by its own soils and stones. It
 * would take Hell's ground for a bottomless hole and dig a trench around it.
 */
@Mixin(BlendingData.class)
public class BlendingDataMixin {
   @Inject(method = "getHeightAtXZ", at = @At("HEAD"), cancellable = true)
   private void hellGround(ChunkAccess chunk, int x, int z, CallbackInfoReturnable<Integer> info) {
      if (OldGround.isHell(chunk)) {
         info.setReturnValue(OldGround.height(chunk, x, z));
      }
   }
}
