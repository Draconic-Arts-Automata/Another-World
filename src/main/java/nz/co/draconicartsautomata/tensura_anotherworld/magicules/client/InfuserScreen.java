package nz.co.draconicartsautomata.tensura_anotherworld.magicules.client;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.InfuserMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

public class InfuserScreen extends AbstractContainerScreen<InfuserMenu> {
    private static final ResourceLocation TEXTURE = Magicules.id("textures/gui/infuser.png");

    public InfuserScreen(InfuserMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int arrow = Math.round(24 * menu.progress());
        if (arrow > 0) graphics.blit(TEXTURE, leftPos + 79, topPos + 34, 176, 0, arrow, 17);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, Component.translatable("tensura_anotherworld.gui.density", String.format(Locale.ROOT, "%,d", menu.density())),
                8, 60, 0x404040, false);
        if (menu.minDensity() > menu.density()) {
            graphics.drawString(font, Component.translatable("tensura_anotherworld.gui.needs", String.format(Locale.ROOT, "%,d", menu.minDensity())),
                    108, 60, 0xA02020, false);
        } else {
            graphics.drawString(font, Component.translatable("tensura_anotherworld.gui.speed", String.format(Locale.ROOT, "%.2f", menu.speed())),
                    108, 60, 0x404040, false);
        }
    }
}
