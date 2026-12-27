package nz.co.draconicartsautomata.tensura_anotherworld.magicules.compat.jei;

import io.github.manasmods.tensura.recipe.KilnMeltingRecipe;
import io.github.manasmods.tensura.recipe.KilnMixingRecipe;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.MachineSwitch;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.InfusionRecipe;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * JEI: an infusion category, and the Alloy Kiln as a catalyst on Tensura's own kiln categories (it runs
 * exactly those recipes). Loaded by JEI only, so it never touches a dedicated server.
 */
@JeiPlugin
public final class MagiculesJei implements IModPlugin {
    static final RecipeType<InfusionRecipe> INFUSION = RecipeType.create(Magicules.MOD_ID, "infusion", InfusionRecipe.class);
    /** Tensura's JEI categories (ids from Tensura's own JEI plugin). */
    private static final RecipeType<KilnMeltingRecipe> TENSURA_MELTING =
            new RecipeType<>(ResourceLocation.fromNamespaceAndPath("tensura", "kiln/melting"), KilnMeltingRecipe.class);
    private static final RecipeType<KilnMixingRecipe> TENSURA_MIXING =
            new RecipeType<>(ResourceLocation.fromNamespaceAndPath("tensura", "kiln/mixing"), KilnMixingRecipe.class);

    @Override
    public ResourceLocation getPluginUid() {
        return Magicules.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new InfusionCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        // magic ore is never mined from generated veins in this pack: it forms in the world (lore ore, doc 04)
        for (String id : new String[]{"tensura:magic_ore_block", "tensura:magic_ore_shard", "tensura_anotherworld:magisteel_ore",
                "tensura_anotherworld:deepslate_magisteel_ore", "tensura_anotherworld:raw_magisteel"}) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            if (item != net.minecraft.world.item.Items.AIR) registration.addIngredientInfo(new ItemStack(item), VanillaTypes.ITEM_STACK,
                    Component.translatable("jei.tensura_anotherworld.info." + ResourceLocation.parse(id).getPath()));
        }
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (!MachineSwitch.INFUSER.get()) return;                // no infuser in this pack: no page for it
        registration.addRecipes(INFUSION, level.getRecipeManager().getAllRecipesFor(ModRegistries.INFUSION.get())
                .stream().map(RecipeHolder::value).toList());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (MachineSwitch.INFUSER.get()) registration.addRecipeCatalyst(new ItemStack(ModRegistries.INFUSER_ITEM.get()), INFUSION);
        if (MachineSwitch.ALLOY_KILN.get()) registration.addRecipeCatalyst(new ItemStack(ModRegistries.ALLOY_KILN_ITEM.get()), TENSURA_MELTING, TENSURA_MIXING);
    }
}
