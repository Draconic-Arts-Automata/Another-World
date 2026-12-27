package nz.co.draconicartsautomata.tensura_anotherworld.races.compat.jei;

import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * JEI information pages for the races module's items and blocks: what each is for and where it comes from (most of them
 * are found or earned, not crafted). Text in the lang file under {@code jei.tensura_anotherworld.info.<id>}.
 */
@JeiPlugin
public final class RacesJei implements IModPlugin {
    private static final String[] INFO = {"spirit_stone", "spirit_stone_ore", "spirit_rock", "fairy_vessel", "dryas_heartwood",
            "dryas_log", "dryas_sapling", "royal_jelly", "true_dragon_factor", "storm_scale", "frost_scale", "flame_scale", "star_scale", "elemental_lord_core", "elemental_shrine",
            "lord_altar", "spirit_gate", "jewel_of_industry", "jewel_of_mysteries", "crown_of_nations"};

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Races.MOD_ID, "races_jei");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (String id : INFO) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Races.MOD_ID, id));
            if (item == net.minecraft.world.item.Items.AIR) continue;                 // a block with no item (the gate, the altar)
            registration.addIngredientInfo(new ItemStack(item), VanillaTypes.ITEM_STACK,
                    Component.translatable("jei." + Races.MOD_ID + ".info." + id));
        }
        registration.addIngredientInfo(new ItemStack(RacesItems.SPIRIT_STONE.get()), VanillaTypes.ITEM_STACK,
                Component.translatable("jei." + Races.MOD_ID + ".info.spirit_world"), Component.translatable("jei." + Races.MOD_ID + ".info.spirit_places"));
    }
}
