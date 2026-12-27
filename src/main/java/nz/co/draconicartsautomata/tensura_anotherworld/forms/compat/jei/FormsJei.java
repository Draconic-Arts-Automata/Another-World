package nz.co.draconicartsautomata.tensura_anotherworld.forms.compat.jei;

import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** JEI information page for the Scroll of Polymorph (and where the Curse of Shapes comes from). */
@JeiPlugin
public final class FormsJei implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("tensura_anotherworld", "forms_jei");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addIngredientInfo(new ItemStack(Forms.POLYMORPH_SCROLL.get()), VanillaTypes.ITEM_STACK,
                Component.translatable("jei.tensura_anotherworld.info.scroll_of_polymorph"));
    }
}
