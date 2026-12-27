package nz.co.draconicartsautomata.tensura_anotherworld.races.mixin;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tensura's kiln still asks the old fuel list, which NeoForge no longer uses. Decorative Blocks adds to that list before
 * it exists, so the first piece of coal in a kiln stopped the server, and again at every start. This answers first, from
 * the burn times NeoForge really uses, so the kiln burns whatever a furnace burns.
 */
@Mixin(value = AbstractFurnaceBlockEntity.class, priority = 500)
public abstract class FurnaceFuelMixin {
    @Unique
    private static volatile Map<Item, Integer> races$fuel;

    @Inject(method = "getFuel", at = @At("HEAD"), cancellable = true)
    private static void races$realFuel(CallbackInfoReturnable<Map<Item, Integer>> cir) {
        Map<Item, Integer> fuel = races$fuel;
        if (fuel == null) {
            fuel = new LinkedHashMap<>();
            for (Item item : BuiltInRegistries.ITEM) {
                int time = item.getDefaultInstance().getBurnTime(null);
                if (time > 0) fuel.put(item, time);
            }
            races$fuel = fuel;
        }
        cir.setReturnValue(fuel);
    }

    /** NeoForge clears its list when data is loaded again; so does this. */
    @Inject(method = "invalidateCache", at = @At("HEAD"))
    private static void races$forget(CallbackInfo ci) {
        races$fuel = null;
    }
}
