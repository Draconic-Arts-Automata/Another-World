package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.FormattedCharSequence;

import java.util.Locale;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** At a labyrinth's gate: where to begin and whom to go in after on the left, who came farthest on the right. */
final class LabyrinthScreen extends Screen {
    private static final String K = "screen.tensura_anotherworld.labyrinth.";
    private static final int WIDE = 320, HIGH = 216, HALF = WIDE / 2, EDGE = 10, ROW = 22, PARTIES = 2;
    private final LabyrinthPayloads.Open at;
    private int left, top, partiesAt;

    private LabyrinthScreen(LabyrinthPayloads.Open at) {
        super(Component.translatable(K + "title", at.nation()));
        this.at = at;
    }

    static void open(LabyrinthPayloads.Open at) {
        Minecraft.getInstance().setScreen(new LabyrinthScreen(at));
    }

    @Override
    protected void init() {
        left = (width - WIDE) / 2;
        top = (height - HIGH) / 2;
        int wide = (HALF - EDGE * 2 - 4) / 2, i = 0;
        for (int floor : at.starts()) {
            add(Component.translatable(K + "from", floor), new LabyrinthPayloads.Enter(at.gate(), floor), left + EDGE + i % 2 * (wide + 4), top + 48 + i / 2 * ROW, wide);
            i++;
        }
        partiesAt = top + 48 + (i + 1) / 2 * ROW + 4;
        List<LabyrinthPayloads.Party> parties = at.parties().subList(0, Math.min(PARTIES, at.parties().size()));
        for (int p = 0; p < parties.size(); p++) {
            LabyrinthPayloads.Party party = parties.get(p);
            add(Component.translatable(K + "join", party.who(), party.floor()), new LabyrinthPayloads.Join(at.gate(), party.run()),
                    left + EDGE, partiesAt + 11 + p * ROW, HALF - EDGE * 2);
        }
    }

    private void add(Component text, CustomPacketPayload what, int x, int y, int wide) {
        addRenderableWidget(Button.builder(text, b -> {
            PacketDistributor.sendToServer(what);
            onClose();
        }).bounds(x, y, wide, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        g.fill(left - 1, top - 1, left + WIDE + 1, top + HIGH + 1, 0xFF7C6BB0);
        g.fill(left, top, left + WIDE, top + HIGH, 0xF0181524);
        g.fill(left + HALF, top + 24, left + HALF + 1, top + HIGH - 40, 0xFF3C3358);
        g.fill(left + EDGE, top + HIGH - 36, left + WIDE - EDGE, top + HIGH - 35, 0xFF3C3358);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawCenteredString(font, title, left + WIDE / 2, top + 8, 0xFFE9DDFF);
        g.drawString(font, Component.translatable(K + "floors", at.floors()), left + EDGE, top + 24, 0xFFC8C0DC);
        g.drawString(font, at.passed() == 0 ? Component.translatable(K + "none_passed") : Component.translatable(K + "passed", at.passed()), left + EDGE, top + 35, 0xFFC8C0DC);
        Component seeps = Component.translatable(K + "magicules", String.format(Locale.ROOT, "%,.0f", at.magicules()));
        g.drawString(font, seeps, left + EDGE, top + HIGH - 48, at.magicules() < Run.FULLER_FROM ? 0xFF8A82A0 : 0xFF9FD6C8);
        if (!at.parties().isEmpty()) g.drawString(font, Component.translatable(K + "parties"), left + EDGE, partiesAt, 0xFFC8C0DC);
        int x = left + HALF + EDGE, y = top + 24;
        g.drawString(font, Component.translatable(K + "board"), x, y, 0xFFE9DDFF);
        if (at.board().isEmpty()) g.drawString(font, Component.translatable(K + "nobody"), x, y + 13, 0xFF8A82A0);
        for (int i = 0; i < at.board().size(); i++) {
            Labyrinths.Entry e = at.board().get(i);
            int row = y + 13 + i * 13;
            String score = String.valueOf(e.score());
            Component floor = Component.translatable(K + "floor", e.floor());
            int end = left + WIDE - EDGE, scoreAt = end - 30, floorAt = scoreAt - 4 - font.width(floor);
            g.drawString(font, font.plainSubstrByWidth(i + 1 + ". " + e.name(), floorAt - x - 4), x, row, i == 0 ? 0xFFFFD75E : 0xFFFFFFFF);
            g.drawString(font, floor, floorAt, row, 0xFF9FD6C8);
            g.drawString(font, score, end - font.width(score), row, 0xFFC8C0DC);
        }
        int line = top + HIGH - 30;
        for (FormattedCharSequence s : font.split(at.next(), WIDE - EDGE * 2).stream().limit(3).toList()) {
            g.drawString(font, s, left + EDGE, line, 0xFF8A82A0);
            line += 10;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
