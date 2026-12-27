package nz.co.draconicartsautomata.tensura_anotherworld.magicules.compat.jei;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.MagiculesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.InfusionRecipe;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

class InfusionCategory implements IRecipeCategory<InfusionRecipe> {
    private final IDrawable icon;
    private final IDrawableAnimated arrow;

    InfusionCategory(IGuiHelper gui) {
        icon = gui.createDrawableItemStack(new ItemStack(ModRegistries.INFUSER_ITEM.get()));
        arrow = gui.createAnimatedRecipeArrow(60);
    }

    @Override
    public RecipeType<InfusionRecipe> getRecipeType() {
        return MagiculesJei.INFUSION;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.tensura_anotherworld.infuser");
    }

    @Override
    public int getWidth() {
        return 120;
    }

    @Override
    public int getHeight() {
        return 44;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, InfusionRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 10, 4).setStandardSlotBackground().addIngredients(recipe.input());
        builder.addSlot(RecipeIngredientRole.OUTPUT, 92, 4).setOutputSlotBackground().addItemStack(recipe.result());
    }

    @Override
    public void draw(InfusionRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        arrow.draw(graphics, 46, 4);
        // the reference density lives in the server config; on a client it shows the default unless synced
        String text = String.format(Locale.ROOT, "%,d ticks @ %,.0f", recipe.time(), MagiculesConfig.REFERENCE_DENSITY.getDefault());
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, Component.translatable("tensura_anotherworld.jei.infusion_time", text), 0, 24, 0x606060, false);
        if (recipe.minDensity() > 0) {
            graphics.drawString(font, Component.translatable("tensura_anotherworld.jei.needs",
                    String.format(Locale.ROOT, "%,.0f", recipe.minDensity())), 0, 33, 0xA02020, false);
        }
    }
}
