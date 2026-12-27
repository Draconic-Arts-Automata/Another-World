package nz.co.draconicartsautomata.tensura_anotherworld.hell.mixin;

import nz.co.draconicartsautomata.tensura_anotherworld.hell.client.VeilView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Under the false mountain Distant Horizons would draw the mountain's far side from its own memory. Its public switch is no
 * help: it is written into the player's settings.
 */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.render.renderer.LodRenderer", remap = false)
public class LodRendererMixin {
   @Inject(method = {"render", "renderDeferred"}, at = @At("HEAD"), cancellable = true, remap = false, require = 0)
   private void hideMountain(CallbackInfo info) {
      if (VeilView.isUnder()) {
         info.cancel();
      }
   }
}
