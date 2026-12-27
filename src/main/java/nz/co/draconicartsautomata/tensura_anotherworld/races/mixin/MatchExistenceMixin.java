package nz.co.draconicartsautomata.tensura_anotherworld.races.mixin;

import io.github.manasmods.manascore.storage.api.Storage;
import io.github.manasmods.manascore.storage.api.StorageHolder;
import io.github.manasmods.tensura.storage.ep.ExistenceStorage;
import nz.co.draconicartsautomata.nations.match.Matches;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/** Whom somebody has sworn to leave alone (a nation's people their leader) they fight all the same in a match against them. */
@Mixin(value = ExistenceStorage.class, remap = false)
public abstract class MatchExistenceMixin extends Storage {
    private MatchExistenceMixin(StorageHolder holder) {
        super(holder);
    }

    @Inject(method = "isTargetNeutral", at = @At("HEAD"), cancellable = true)
    private void races$rival(UUID target, CallbackInfoReturnable<Boolean> cir) {
        if (!(holder instanceof Entity e) || !(e.level() instanceof ServerLevel level) || !Matches.fighting(e)) return;
        Entity other = level.getEntity(target);
        if (other != null && Matches.rivals(e, other)) cir.setReturnValue(false);
    }
}
