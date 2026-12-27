package nz.co.draconicartsautomata.tensura_anotherworld.races.mixin;

import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Lengthen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tensura's evolution lines, lengthened by ours ({@link Lengthen}) wherever anything asks a race where it goes. */
@Mixin(value = ManasRaceInstance.class, remap = false)
public abstract class RaceInstanceMixin {
    @Inject(method = "getNextEvolutions", at = @At("RETURN"), cancellable = true)
    private void races$next(LivingEntity entity, CallbackInfoReturnable<List<ManasRace>> cir) {
        cir.setReturnValue(Lengthen.next(((ManasRaceInstance) (Object) this).getRaceId(), cir.getReturnValue()));
    }

    @Inject(method = "getPreviousEvolutions", at = @At("RETURN"), cancellable = true)
    private void races$previous(LivingEntity entity, CallbackInfoReturnable<List<ManasRace>> cir) {
        cir.setReturnValue(Lengthen.previous(((ManasRaceInstance) (Object) this).getRaceId(), cir.getReturnValue()));
    }

    @Inject(method = "getDefaultEvolution", at = @At("RETURN"), cancellable = true)
    private void races$defaultEvolution(LivingEntity entity, CallbackInfoReturnable<ManasRace> cir) {
        cir.setReturnValue(Lengthen.defaultEvolution(((ManasRaceInstance) (Object) this).getRaceId(), cir.getReturnValue()));
    }
}
