package nz.co.draconicartsautomata.tensura_anotherworld.races.mixin;

import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.SubordinateHelper;
import nz.co.draconicartsautomata.nations.match.Matches;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Rivals in a match are no allies while it lasts, though one may serve the other: Tensura cancels every blow between those. */
@Mixin(value = SubordinateHelper.class, remap = false)
public abstract class MatchSubordinateMixin {
    @Inject(method = "isAlly(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private static void races$rivals(LivingEntity a, LivingEntity b, CallbackInfoReturnable<Boolean> cir) {
        if (a != null && b != null && Matches.rivals(a, b)) cir.setReturnValue(false);
    }

    @Inject(method = "isSubordinate(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private static void races$rivalServant(LivingEntity a, LivingEntity b, CallbackInfoReturnable<Boolean> cir) {
        if (a != null && b != null && Matches.rivals(a, b)) cir.setReturnValue(false);
    }

    @Inject(method = "isSubordinate(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/tensura/storage/ep/IExistence;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void races$rivalServantOf(LivingEntity a, LivingEntity b, IExistence existence, CallbackInfoReturnable<Boolean> cir) {
        if (a != null && b != null && Matches.rivals(a, b)) cir.setReturnValue(false);
    }
}
