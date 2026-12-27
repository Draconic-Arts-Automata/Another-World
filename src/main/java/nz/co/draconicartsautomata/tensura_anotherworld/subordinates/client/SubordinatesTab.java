package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.client;

import nz.co.draconicartsautomata.esicore.client.CharacterScreen;
import nz.co.draconicartsautomata.esicore.client.CharacterStyle;
import nz.co.draconicartsautomata.esicore.client.CharacterTab;
import nz.co.draconicartsautomata.esicore.client.LacquerButton;
import nz.co.draconicartsautomata.esicore.client.Layout;
import nz.co.draconicartsautomata.esicore.client.Layouts;
import nz.co.draconicartsautomata.esicore.client.Sheet;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Command;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.RosterView;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.SubordinatePayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The Subordinates page of the Character screen (the "SlimePack Screens" canvas): Thought Communication's orders - the
 * order to give (chosen with the arrows: a preset, follow, stay, guard, patrol or a stance) and Broadcast - over a table of every subordinate (name, race, EP,
 * its preset; those away greyed), each one told the order or its own screen opened (the table scrolls); the server's
 * answer at the table's foot. Laid out by {@code layouts/subordinates_page.json}.
 */
public class SubordinatesTab implements CharacterTab {
    private static final ResourceLocation LAYOUT = ResourceLocation.fromNamespaceAndPath(Subordinates.MOD_ID, "subordinates_page");
    private static final String K = "screen.tensura_anotherworld.subordinates.";
    /** Latest view from the server (null until the first answer). */
    private static RosterView view;
    /** The order to give (chosen with the arrows): one of the master's presets, then the {@link Command}s after them. */
    private static int order = -1;
    private final Sheet sheet = new Sheet();
    private int scroll;
    private int listX, listY, listW, listH;

    /** A view arrived: keep it and lay the open screen out again. */
    public static void receive(RosterView v) {
        view = v;
        if (order < 0 || order >= orders(v)) order = Math.max(0, v.active());
        CharacterScreen.refreshOpen();
    }

    private static int orders(RosterView v) {
        return v.presets().size() + Command.values().length;
    }

    /** Gives the chosen order to one subordinate, or to all ("" as its id). */
    private static void give(String sub) {
        int presets = view.presets().size();
        PacketDistributor.sendToServer(order >= presets ? new SubordinatePayloads.Order("command", sub, order - presets)
                : new SubordinatePayloads.Order(sub.isEmpty() ? "broadcast" : "tell", sub, order));
    }

    @Override
    public Component title() {
        return Component.translatable(K + "tab");
    }

    @Override
    public Optional<ResourceLocation> icon() {
        return Optional.of(ResourceLocation.fromNamespaceAndPath(Subordinates.MOD_ID, "character/icon_subordinates"));
    }

    @Override
    public int accent() {
        return Layouts.get(LAYOUT).colour("accent", 0xFFF0B46A) & 0xFFFFFF;
    }

    @Override
    public Optional<Component> subtitle(Player player) {
        return view == null ? Optional.empty() : Optional.of(Component.translatable(K + "subtitle", view.rows().size()));
    }

    @Override
    public boolean card() {
        return false;
    }

    @Override
    public void opened() {
        PacketDistributor.sendToServer(new SubordinatePayloads.Order("refresh", "", 0));
    }

    @Override
    public void init(CharacterScreen screen, int x, int y, int w, int h) {
        sheet.clear();
        CharacterStyle s = screen.style();
        Font font = Minecraft.getInstance().font;
        if (view == null) {
            sheet.add((g, mx, my) -> {
                s.card(g, x, y, w, h);
                s.text(g, font, Component.translatable(K + "loading"), x + s.padX, y + s.padY, s.muted);
            });
            return;
        }
        Layout l = Layouts.get(LAYOUT);
        int ordersH = l.i("orders.h", 34);
        layOrders(screen, s, font, x, y, w, ordersH);
        layRoster(screen, s, font, l, x, y + ordersH + s.gap, w, h - ordersH - s.gap);
    }

    /** The order to give (arrows) and Broadcast; without Thought Communication, what it would take. */
    private void layOrders(CharacterScreen screen, CharacterStyle s, Font font, int x, int y, int w, int h) {
        int left = x + s.padX, inner = w - 2 * s.padX, accent = accent(), ty = y + (h - 8) / 2;
        Component heading = Component.translatable(K + "orders");
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, heading, left, ty, s.heading);
        });
        int after = left + font.width(heading) + 12;
        if (!view.thought() || view.presets().isEmpty()) {
            Component why = Component.translatable(K + "no_thought");
            Component fitted = CharacterStyle.fit(font, why, left + inner - after);
            sheet.add((g, mx, my) -> s.textRight(g, font, fitted, left + inner, ty, s.muted));
            if (fitted != why) sheet.tip(after, y, left + inner - after, h, List.of(why));
            return;
        }
        int bh = 20, by = y + (h - bh) / 2, castW = 80, arrowW = 18, nameW = 124;
        int castX = left + inner - castW, nextX = castX - 8 - arrowW, nameX = nextX - nameW, prevX = nameX - arrowW;
        int presets = view.presets().size();
        String told = order < presets ? "preset_order" : "do." + Command.values()[order - presets].id();
        Component full = order < presets ? Component.translatable(K + told, order + 1, view.presets().get(order)) : Component.translatable(K + told);
        Component name = CharacterStyle.fit(font, full, nameW - 6);
        sheet.tip(nameX, y, nameW, h, List.of(full, Component.translatable(K + told + ".tip")));
        sheet.add((g, mx, my) -> s.textCentred(g, font, name, nameX + nameW / 2, ty, s.value));
        screen.add(LacquerButton.plain(s, Component.literal("<"), b -> {
            order = Math.floorMod(order - 1, orders(view));
            CharacterScreen.refreshOpen();
        }, prevX, by, arrowW, bh));
        screen.add(LacquerButton.plain(s, Component.literal(">"), b -> {
            order = Math.floorMod(order + 1, orders(view));
            CharacterScreen.refreshOpen();
        }, nextX, by, arrowW, bh));
        LacquerButton cast = LacquerButton.accent(s, accent, Component.translatable(K + "broadcast"),
                b -> give(""), castX, by, castW, bh);
        cast.active = view.rows().stream().anyMatch(RosterView.Row::here);
        screen.add(cast);
    }

    /** Every subordinate: name, race, EP, its preset; Tell and Open for those here, "away" for the rest. */
    private void layRoster(CharacterScreen screen, CharacterStyle s, Font font, Layout l, int x, int y, int w, int h) {
        int left = x + s.padX, inner = w - 2 * s.padX, accent = accent();
        int rowH = l.i("table.row_h", 20), nameW = l.i("table.name_w", 96), raceW = l.i("table.race_w", 104), epRight = l.i("table.ep_right", 270),
                presetX = l.i("table.preset_x", 280), bw = l.i("table.button_w", 38), bh = 16;
        Optional<Component> said = view.message().map(m -> Component.translatable(m.key(), m.args().toArray()));
        int saidColour = view.message().map(m -> m.ok() ? s.good : s.warn).orElse(s.muted);
        int footH = said.isPresent() ? s.line : 0;
        Component[] head = {Component.translatable(K + "col_name"), Component.translatable(K + "col_race"), Component.translatable(K + "col_ep"),
                Component.translatable(K + "col_preset")};
        int headY = y + s.padY;
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, head[0], left, headY, s.muted);
            s.text(g, font, head[1], left + nameW + 4, headY, s.muted);
            s.textRight(g, font, head[2], left + epRight, headY, s.muted);
            s.text(g, font, head[3], left + presetX, headY, s.muted);
            s.rule(g, left, headY + 11, inner);
        });
        said.ifPresent(c -> {
            Component fitted = CharacterStyle.fit(font, c, inner);
            sheet.add((g, mx, my) -> s.text(g, font, fitted, left, y + h - s.padY - 8, saidColour));
            if (fitted != c) sheet.tip(left, y + h - s.padY - 10, inner, 11, List.of(c));
        });
        listX = x;
        listY = headY + 14;
        listW = w;
        listH = y + h - s.padY - footH - listY;
        int visible = Math.max(1, listH / rowH);
        scroll = Mth.clamp(scroll, 0, Math.max(0, view.rows().size() - visible));
        if (view.rows().isEmpty()) {
            Component none = Component.translatable(K + "none");
            sheet.add((g, mx, my) -> s.wrapped(g, font, none, left, listY + 4, inner, s.muted));
            return;
        }
        for (int i = 0; i < visible && scroll + i < view.rows().size(); i++) {
            RosterView.Row r = view.rows().get(scroll + i);
            int ry = listY + i * rowH, ty = ry + (rowH - 8) / 2;
            boolean here = r.here();
            Component name = CharacterStyle.fit(font, Component.literal(r.name()), nameW);
            Component kind = CharacterStyle.fit(font, r.kind(), raceW);
            Component ep = Component.literal(String.format(Locale.ROOT, "%,.0f", r.ep()));
            Component chip = Component.translatable(K + "preset_short", r.preset() + 1);
            sheet.add((g, mx, my) -> {
                if (here && Sheet.over(mx, my, left, ry, inner, rowH)) g.fill(left, ry, left + inner - 4, ry + rowH, s.well);
                s.text(g, font, name, left, ty, here ? s.value : s.muted);
                s.text(g, font, kind, left + nameW + 4, ty, here ? s.text : s.muted);
                s.textRight(g, font, ep, left + epRight, ty, here ? s.value : s.muted);
                s.chip(g, font, left + presetX, ry + (rowH - s.chipHeight()) / 2, chip,
                        here ? s.accentEdge(0xFF000000 | accent) : s.cardEdge, here ? s.accentLight(0xFF000000 | accent) : s.muted);
            });
            if (name.getString().length() < r.name().length()) sheet.tip(left, ry, nameW, rowH, List.of(Component.literal(r.name()), r.kind()));
            if (here) {
                sheet.tip(left + presetX, ry, s.chipWidth(font, chip), rowH, List.of(chip, Component.translatable(K + "doing." + r.doing()),
                        Component.translatable(K + "stance", Component.translatable(K + "do." + r.stance()))));
            }
            int openX = left + inner - 4 - bw, tellX = openX - 4 - bw;
            if (!here) {
                Component away = Component.translatable(K + "away").withStyle(ChatFormatting.ITALIC);
                sheet.add((g, mx, my) -> s.textRight(g, font, away, openX + bw - 4, ty, s.muted));
                continue;
            }
            if (view.thought()) {
                screen.add(LacquerButton.plain(s, Component.translatable(K + "tell"),
                        b -> give(r.id()), tellX, ry + (rowH - bh) / 2, bw, bh));
            }
            screen.add(LacquerButton.plain(s, Component.translatable(K + "open"),
                    b -> PacketDistributor.sendToServer(new SubordinatePayloads.Order("open", r.id(), 0)), openX, ry + (rowH - bh) / 2, bw, bh));
        }
        int total = view.rows().size(), first = scroll;
        sheet.add((g, mx, my) -> s.scrollbar(g, x + w - 4, listY, visible * rowH, first, visible, total));
    }

    @Override
    public boolean scrolled(double mouseX, double mouseY, double scrollY) {
        if (view == null || !Sheet.over((int) mouseX, (int) mouseY, listX, listY, listW, listH)) return false;
        int before = scroll;
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
        return scroll != before;
    }

    @Override
    public List<Component> tooltip(int mouseX, int mouseY) {
        return sheet.tooltip(mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics g, Font font, int x, int y, int w, int h, int mouseX, int mouseY) {
        sheet.draw(g, mouseX, mouseY);
    }
}
