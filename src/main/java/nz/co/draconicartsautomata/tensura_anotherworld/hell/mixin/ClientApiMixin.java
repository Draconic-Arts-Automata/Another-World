package nz.co.draconicartsautomata.tensura_anotherworld.hell.mixin;

import nz.co.draconicartsautomata.tensura_anotherworld.hell.client.VeilView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Distant Horizons blends the edge of the loaded land into its own last picture. Under the false mountain no new picture is
 * drawn (LodRendererMixin), so the old one from outside would stay and leave dark, half-drawn land behind.
 */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.api.internal.ClientApi", remap = false)
public class ClientApiMixin {
   @Inject(method = {"renderFadeOpaque", "renderFadeTransparent"}, at = @At("HEAD"), cancellable = true, remap = false, require = 0)
   private void leaveEdge(CallbackInfo info) {
      if (VeilView.isUnder()) {
         info.cancel();
      }
   }
}
