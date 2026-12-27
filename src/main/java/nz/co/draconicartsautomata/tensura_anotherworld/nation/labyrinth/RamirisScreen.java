package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Stretch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Talking with Ramiris: herself on the left, what she says and wants on the right, the answer below. */
final class RamirisScreen extends Screen {
    private static final int WIDE = 320, HIGH = 190, HER = 96, EDGE = 10;
    private final LabyrinthPayloads.Talk talk;
    private int left, top;

    private RamirisScreen(LabyrinthPayloads.Talk talk) {
        super(Component.translatable("entity.tensura_anotherworld.ramiris"));
        this.talk = talk;
    }

    static void open(LabyrinthPayloads.Talk talk) {
        Minecraft.getInstance().setScreen(new RamirisScreen(talk));
    }

    @Override
    protected void init() {
        left = (width - WIDE) / 2;
        top = (height - HIGH) / 2;
        int y = top + HIGH - 28, x = left + HER + EDGE, wide = WIDE - HER - EDGE * 2;
        if (!talk.answer().isEmpty()) {
            addRenderableWidget(Button.builder(Component.translatable("screen.tensura_anotherworld.ramiris." + talk.answer()), b ->
                    PacketDistributor.sendToServer(new LabyrinthPayloads.Answer(talk.her(), talk.answer()))).bounds(x, y, wide - 64, 20).build());
            addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(x + wide - 60, y, 60, 20).build());
        } else addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(x, y, wide, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        g.fill(left - 1, top - 1, left + WIDE + 1, top + HIGH + 1, 0xFF7C6BB0);
        g.fill(left, top, left + WIDE, top + HIGH, 0xF0181524);
        g.fill(left + 6, top + 6, left + HER, top + HIGH - 6, 0xFF241E38);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        if (minecraft != null && minecraft.level != null && minecraft.level.getEntity(talk.her()) instanceof LivingEntity her)
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, left + 6, top + 6, left + HER, top + HIGH - 6, 105, 0.0F, mouseX, mouseY, her);
        int x = left + HER + EDGE, wide = WIDE - HER - EDGE * 2, y = top + 10;
        g.drawString(font, title, x, y, 0xFFFFE08A);
        y += 15;
        for (Component line : talk.lines()) {
            for (FormattedCharSequence s : font.split(line, wide)) {
                g.drawString(font, s, x, y, 0xFFE9E4F5);
                y += 10;
            }
            y += 4;
        }
        for (Stretch.Amount a : talk.wishes()) {
            ItemStack what = Labyrinth.stack(a);
            int has = minecraft == null || minecraft.player == null ? 0 : Math.min(a.count(), minecraft.player.getInventory().countItem(what.getItem()));
            g.renderItem(what, x, y);
            g.drawString(font, what.getHoverName(), x + 21, y + 4, 0xFFE9E4F5);
            String count = has + " / " + a.count();
            g.drawString(font, count, x + wide - font.width(count), y + 4, has >= a.count() ? 0xFF8FE0A0 : 0xFFC8C0DC);
            y += 18;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
