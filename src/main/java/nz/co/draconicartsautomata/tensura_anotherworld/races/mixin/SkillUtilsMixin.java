package nz.co.draconicartsautomata.tensura_anotherworld.races.mixin;

import io.github.manasmods.tensura.ability.SkillUtils;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.SpiritWorld;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Spirit World is one of Tensura's spiritual worlds (Hell, the Labyrinth, the boss arena): spiritual bodies are at home there. */
@Mixin(value = SkillUtils.class, remap = false)
public abstract class SkillUtilsMixin {
    @Inject(method = "inSpiritualWorld", at = @At("HEAD"), cancellable = true)
    private static void races$spiritWorld(ResourceKey<Level> dimension, CallbackInfoReturnable<Boolean> cir) {
        if (dimension == SpiritWorld.LEVEL) cir.setReturnValue(true);
    }
}
