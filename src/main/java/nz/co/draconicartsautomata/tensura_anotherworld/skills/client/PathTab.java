package nz.co.draconicartsautomata.tensura_anotherworld.skills.client;

import nz.co.draconicartsautomata.esicore.client.CharacterScreen;
import nz.co.draconicartsautomata.esicore.client.CharacterStyle;
import nz.co.draconicartsautomata.esicore.client.CharacterTab;
import nz.co.draconicartsautomata.esicore.client.Layouts;
import nz.co.draconicartsautomata.esicore.client.Sheet;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.UltimatePath;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.network.PathPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The Ultimates page of the Character screen: the ultimate skills not yet held, those the player's own skills or race
 * lead to first (a list that scrolls; press one), and beside it what the chosen one is, everything it asks - each a
 * mark, counted things with a bar - and what goes into it. Laid out by {@code layouts/paths_page.json}.
 */
public class PathTab implements CharacterTab {
    private static final ResourceLocation LAYOUT = Skills.id("paths_page");
    private static final String K = "screen.tensura_anotherworld.paths.";
    @Nullable
    private static PathPayloads.View view;
    private final Sheet sheet = new Sheet();
    private int scroll, chosen;
    private int listX, listY, listW, listH;

    public static void receive(PathPayloads.View v) {
        view = v;
        CharacterScreen.refreshOpen();
    }

    @Override
    public Component title() {
        return Component.translatable(K + "tab");
    }

    @Override
    public Optional<ResourceLocation> icon() {
        return Optional.of(Skills.id("character/icon_paths"));
    }

    @Override
    public int accent() {
        return Layouts.get(LAYOUT).colour("accent", 0xFFFF9FB6) & 0xFFFFFF;
    }

    @Override
    public Optional<Component> subtitle(Player player) {
        return view == null ? Optional.empty() : Optional.of(Component.translatable(K + "subtitle", view.held()));
    }

    @Override
    public boolean card() {
        return false;
    }

    @Override
    public void opened() {
        PacketDistributor.sendToServer(new PathPayloads.Request());
    }

    @Override
    public void init(CharacterScreen screen, int x, int y, int w, int h) {
        sheet.clear();
        CharacterStyle s = screen.style();
        Font font = Minecraft.getInstance().font;
        if (view == null || view.paths().isEmpty()) {
            Component text = Component.translatable(K + (view == null ? "loading" : "all"));
            sheet.add((g, mx, my) -> {
                s.card(g, x, y, w, h);
                s.wrapped(g, font, text, x + s.padX, y + s.padY, w - 2 * s.padX, s.muted);
            });
            return;
        }
        chosen = Mth.clamp(chosen, 0, view.paths().size() - 1);
        int leftW = Layouts.get(LAYOUT).i("list.w", 200);
        layList(s, font, x, y, leftW, h, view.paths());
        layPath(s, font, x + leftW + s.gap, y, w - leftW - s.gap, h, view.paths().get(chosen));
    }

    private void layList(CharacterStyle s, Font font, int x, int y, int w, int h, List<UltimatePath> paths) {
        int left = x + s.padX, inner = w - 2 * s.padX, rowH = Layouts.get(LAYOUT).i("list.row_h", 14), accent = accent();
        long near = paths.stream().filter(UltimatePath::near).count();
        Component heading = Component.translatable(K + "list_heading"), count = Component.translatable(K + "near", near);
        listX = x;
        listY = y + s.padY + s.line + 3;
        listW = w;
        listH = h - (listY - y) - s.padY + 2;
        int visible = Math.max(1, listH / rowH);
        scroll = Mth.clamp(scroll, 0, Math.max(0, paths.size() - visible));
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, heading, left, y + s.padY, s.heading);
            s.textRight(g, font, count, left + inner, y + s.padY, near > 0 ? s.value : s.muted);
        });
        for (int i = scroll; i < Math.min(paths.size(), scroll + visible); i++) {
            UltimatePath p = paths.get(i);
            int ry = listY + (i - scroll) * rowH, index = i;
            Component met = Component.literal(p.met() + " / " + p.needs().size());
            Component name = CharacterStyle.fit(font, p.name(), inner - font.width(met) - 8);
            boolean picked = i == chosen;
            int colour = picked ? s.heading : p.near() ? s.text : s.muted;
            sheet.add((g, mx, my) -> {
                if (picked) s.box(g, x + 3, ry, w - 9, rowH - 1, s.accentFill(accent), s.accentEdge(accent));
                s.text(g, font, name, left, ry + (rowH - 9) / 2, colour);
                s.textRight(g, font, met, left + inner - 2, ry + (rowH - 9) / 2, p.near() ? s.value : s.muted);
            });
            sheet.click(x + 3, ry, w - 9, rowH, name == p.name() ? List.of() : List.of(p.name()), () -> {
                chosen = index;
                CharacterScreen.refreshOpen();
            });
        }
        int first = scroll;
        sheet.add((g, mx, my) -> s.scrollbar(g, x + w - 4, listY, visible * rowH, first, visible, paths.size()));
    }

    private void layPath(CharacterStyle s, Font font, int x, int y, int w, int h, UltimatePath p) {
        int left = x + s.padX, inner = w - 2 * s.padX, accent = 0xFF000000 | accent();
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, CharacterStyle.fit(font, p.name(), inner), left, y + s.padY, s.heading);
        });
        int ry = y + s.padY + s.line + 2, bottom = y + h - s.padY;
        int textAt = ry;
        sheet.add((g, mx, my) -> s.wrapped(g, font, p.description(), left, textAt, inner, s.secondary));
        ry += CharacterStyle.wrappedHeight(font, p.description(), inner) + 6;
        Component needs = Component.translatable(K + "needs");
        int needsAt = ry;
        sheet.add((g, mx, my) -> s.text(g, font, needs, left, needsAt, s.heading));
        ry += s.line + 2;
        for (UltimatePath.Need n : p.needs()) {
            boolean met = n.met(), counted = n.counted();
            Component value = counted ? Component.literal(String.format(Locale.ROOT, "%,.0f / %,.0f", Math.floor(n.have()), n.need())) : Component.empty();
            int labelW = inner - 9 - (counted ? font.width(value) + 6 : 0);
            int labelH = CharacterStyle.wrappedHeight(font, n.label(), labelW), at = ry;
            if (at + labelH > bottom) break;
            sheet.add((g, mx, my) -> {
                s.mark(g, left, at + 1, met, met ? s.good : s.warn);
                s.wrapped(g, font, n.label(), left + 9, at, labelW, met ? s.text : s.secondary);
                if (counted) {
                    s.textRight(g, font, value, left + inner, at, s.value);
                    s.bar(g, left, at + labelH + 1, inner, 4, n.have() / n.need(), s.well, s.rule, met ? s.good : accent);
                }
            });
            ry += labelH + (counted ? 9 : 3);
        }
        ry += 4;
        for (Component note : p.notes()) {
            int noteH = CharacterStyle.wrappedHeight(font, note, inner), at = ry;
            if (at + noteH > bottom) break;
            sheet.add((g, mx, my) -> s.wrapped(g, font, note, left, at, inner, s.muted));
            ry += noteH + 2;
        }
    }

    @Override
    public boolean clicked(double mouseX, double mouseY, int button) {
        return button == 0 && sheet.clicked(mouseX, mouseY);
    }

    @Override
    public boolean scrolled(double mouseX, double mouseY, double scrollY) {
        if (view == null || !Sheet.over((int) mouseX, (int) mouseY, listX, listY, listW, listH)) return false;
        int before = scroll;
        scroll = Math.max(0, scroll - 3 * (int) Math.signum(scrollY));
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
