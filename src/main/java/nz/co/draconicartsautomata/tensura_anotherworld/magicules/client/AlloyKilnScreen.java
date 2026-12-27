package nz.co.draconicartsautomata.tensura_anotherworld.magicules.client;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.AlloyKilnBlockEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.AlloyKilnMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

public class AlloyKilnScreen extends AbstractContainerScreen<AlloyKilnMenu> {
    private static final ResourceLocation TEXTURE = Magicules.id("textures/gui/alloy_kiln.png");
    /** Pool bars: x, y, width, height inside the GUI. */
    private static final int BAR_Y = 17, BAR_H = 52, BAR_W = 10, LEFT_X = 72, RIGHT_X = 88;

    public AlloyKilnScreen(AlloyKilnMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        Component empty = Component.translatable("tensura_anotherworld.gui.empty");
        int bw = font.width(empty) + 8;                                   // as wide as its word, against the right edge
        addRenderableWidget(Button.builder(empty, b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AlloyKilnMenu.BUTTON_EMPTY))
                .bounds(leftPos + imageWidth - 6 - bw, topPos + 35, bw, 16).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        int cap = AlloyKilnBlockEntity.CAPACITY;
        if (inBar(mouseX, mouseY, LEFT_X)) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable("tensura_anotherworld.gui.pool.metal",
                    menu.get(AlloyKilnBlockEntity.DATA_LEFT), cap)), mouseX, mouseY);
        } else if (inBar(mouseX, mouseY, RIGHT_X)) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable("tensura_anotherworld.gui.pool.magic",
                    menu.get(AlloyKilnBlockEntity.DATA_RIGHT), cap)), mouseX, mouseY);
        } else if (hoveredSlot != null && hoveredSlot.index == AlloyKilnBlockEntity.TARGET && !hoveredSlot.hasItem()) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable("tensura_anotherworld.gui.target"),
                    Component.translatable("tensura_anotherworld.gui.target.hint")), mouseX, mouseY);
        }
    }

    private boolean inBar(int mouseX, int mouseY, int x) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + BAR_W && mouseY >= topPos + BAR_Y && mouseY < topPos + BAR_Y + BAR_H;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int arrow = Math.round(16 * menu.get(AlloyKilnBlockEntity.DATA_PROGRESS) / 1000f);
        if (arrow > 0) graphics.blit(TEXTURE, leftPos + 62, topPos + 35, 176, 0, 4, arrow); // melt progress, top-down
        bar(graphics, LEFT_X, menu.get(AlloyKilnBlockEntity.DATA_LEFT),
                menu.joined(AlloyKilnBlockEntity.DATA_LEFT_COLOR_LO, AlloyKilnBlockEntity.DATA_LEFT_COLOR_HI));
        bar(graphics, RIGHT_X, menu.get(AlloyKilnBlockEntity.DATA_RIGHT),
                menu.joined(AlloyKilnBlockEntity.DATA_RIGHT_COLOR_LO, AlloyKilnBlockEntity.DATA_RIGHT_COLOR_HI));
    }

    private void bar(GuiGraphics graphics, int x, int amount, int argb) {
        if (amount <= 0) return;
        int h = Math.max(1, Math.round((float) BAR_H * amount / AlloyKilnBlockEntity.CAPACITY));
        int color = (argb >>> 24) == 0 ? argb | 0xFF000000 : argb;
        graphics.fill(leftPos + x, topPos + BAR_Y + BAR_H - h, leftPos + x + BAR_W, topPos + BAR_Y + BAR_H, color);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        int density = menu.joined(AlloyKilnBlockEntity.DATA_DENSITY_LO, AlloyKilnBlockEntity.DATA_DENSITY_HI);
        graphics.drawString(font, Component.translatable("tensura_anotherworld.gui.speed",
                String.format(Locale.ROOT, "%.2f", menu.get(AlloyKilnBlockEntity.DATA_SPEED) / 100f)), 8, 62, 0x404040, false);
                Component densityText = Component.translatable("tensura_anotherworld.gui.density", String.format(Locale.ROOT, "%,d", density));
        graphics.drawString(font, densityText, imageWidth - 8 - font.width(densityText), 6, 0x6040A0, false);
    }
}
