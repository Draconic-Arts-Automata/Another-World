package nz.co.draconicartsautomata.tensura_anotherworld.story.client;

import java.util.List;
import java.util.Optional;
import nz.co.draconicartsautomata.esicore.client.CharacterScreen;
import nz.co.draconicartsautomata.esicore.client.CharacterStyle;
import nz.co.draconicartsautomata.esicore.client.CharacterTab;
import nz.co.draconicartsautomata.esicore.client.LacquerButton;
import nz.co.draconicartsautomata.esicore.client.Sheet;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import nz.co.draconicartsautomata.tensura_anotherworld.story.network.StoryPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The Story page of the character screen: what to do now, who to talk to, and what has happened so far. */
public class StoryTab implements CharacterTab {
    private static final String K = "screen.tensura_anotherworld.story.";
    private static final int ACCENT = 0xD9A441;
    @Nullable
    private static StoryPayloads.Page page;

    private final Sheet sheet = new Sheet();
    private int scroll;
    private int listX;
    private int listY;
    private int listW;
    private int listH;

    public static void receive(@Nullable StoryPayloads.Page now) {
        page = now;
        if (now != null) {
            CharacterScreen.refreshOpen();
        }
    }

    @Override
    public Component title() {
        return Component.translatable(K + "tab");
    }

    @Override
    public Optional<ResourceLocation> icon() {
        return Optional.of(Races.id("character/icon_story"));
    }

    @Override
    public int accent() {
        return ACCENT;
    }

    @Override
    public Optional<Component> subtitle(Player player) {
        return page == null || page.chapter().isEmpty() ? Optional.empty() : Optional.of(Component.literal(page.chapter()));
    }

    @Override
    public boolean card() {
        return false;
    }

    @Override
    public void opened() {
        scroll = 0;
        PacketDistributor.sendToServer(new StoryPayloads.Ask("page"));
    }

    @Override
    public void init(CharacterScreen screen, int x, int y, int w, int h) {
        sheet.clear();
        CharacterStyle s = screen.style();
        Font font = Minecraft.getInstance().font;
        int left = (w - s.gap) * 52 / 100;
        now(screen, s, font, x, y, left, h);
        past(screen, s, font, x + left + s.gap, y, w - left - s.gap, h);
    }

    private void now(CharacterScreen screen, CharacterStyle s, Font font, int x, int y, int w, int h) {
        int at = x + s.padX;
        int inner = w - 2 * s.padX;
        sheet.add((g, mx, my) -> s.card(g, x, y, w, h));
        if (page == null) {
            sheet.add((g, mx, my) -> s.text(g, font, Component.translatable(K + "loading"), at, y + s.padY, s.muted));
            return;
        }
        boolean told = page.title().isEmpty();
        boolean over = told && !page.past().isEmpty();
        Component title = told ? Component.translatable(K + (over ? "over" : "before")) : Component.literal(page.title());
        Component journal = told ? Component.translatable(K + (over ? "over.about" : "before.about")) : Component.literal(page.journal());
        boolean call = !page.caller().isEmpty();
        int foot = y + h - s.padY - (call ? 22 : 0);
        sheet.add((g, mx, my) -> s.text(g, font, CharacterStyle.fit(font, title, inner), at, y + s.padY, s.heading));
        int cy = y + s.padY + s.line + 4;
        int jy = cy;
        sheet.add((g, mx, my) -> s.wrapped(g, font, journal, at, jy, inner, s.text));
        cy += CharacterStyle.wrappedHeight(font, journal, inner) + 6;
        if (!page.goals().isEmpty()) {
            int ry = cy;
            sheet.add((g, mx, my) -> s.rule(g, at, ry, inner));
            cy += 6;
        }
        for (StoryPayloads.Line goal : page.goals()) {
            Component text = Component.literal(goal.text());
            int tall = CharacterStyle.wrappedHeight(font, text, inner - 11);
            if (cy + tall > foot) {
                break;
            }
            int gy = cy;
            sheet.add((g, mx, my) -> {
                s.mark(g, at, gy + 1, goal.met(), goal.met() ? s.good : s.warn);
                s.wrapped(g, font, text, at + 11, gy, inner - 11, goal.met() ? s.good : s.secondary);
            });
            cy += tall + 4;
        }
        if (call) {
            LacquerButton b = LacquerButton.accent(s, ACCENT, Component.translatable(K + "call", Story.name(page.caller())), btn -> {
                PacketDistributor.sendToServer(new StoryPayloads.Ask("call"));
                Minecraft.getInstance().setScreen(null);
            }, at, y + h - s.padY - 18, inner, 18);
            screen.add(b);
            sheet.tip(b.getX(), b.getY(), inner, 18, List.of(Component.translatable(K + "call.about")));
        }
    }

    private void past(CharacterScreen screen, CharacterStyle s, Font font, int x, int y, int w, int h) {
        int at = x + s.padX;
        int inner = w - 2 * s.padX - 6;
        listX = x;
        listY = y + s.padY + s.line + 4;
        listW = w;
        listH = h - (listY - y) - s.padY;
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, Component.translatable(K + "so_far"), at, y + s.padY, s.heading);
        });
        List<StoryPayloads.Past> past = page == null ? List.of() : page.past().reversed();
        if (past.isEmpty()) {
            sheet.add((g, mx, my) -> s.wrapped(g, font, Component.translatable(K + "nothing_yet"), at, listY, inner, s.muted));
            return;
        }
        scroll = Mth.clamp(scroll, 0, past.size() - 1);
        int cy = listY;
        int shown = 0;
        for (int i = scroll; i < past.size(); i++) {
            StoryPayloads.Past p = past.get(i);
            Component recap = Component.literal(p.recap());
            int tall = 14 + CharacterStyle.wrappedHeight(font, recap, inner) + 7;
            if (cy + tall > listY + listH && shown > 0) {
                break;
            }
            int ty = cy;
            sheet.add((g, mx, my) -> {
                s.text(g, font, CharacterStyle.fit(font, Component.literal(p.title()), inner - 44), at, ty + 3, s.value);
                s.wrapped(g, font, recap, at, ty + 15, inner, s.secondary);
            });
            screen.add(LacquerButton.plain(s, Component.translatable(K + "again"), b -> PacketDistributor.sendToServer(new StoryPayloads.Ask("again " + p.id())), at + inner - 38,
                    ty, 38, 13));
            cy += tall;
            shown++;
        }
        int seen = shown;
        int first = scroll;
        if (first > 0 || seen < past.size()) {
            sheet.add((g, mx, my) -> s.scrollbar(g, x + w - 5, listY, listH, first, seen, past.size()));
        }
    }

    @Override
    public boolean scrolled(double mouseX, double mouseY, double scrollY) {
        if (page == null || !Sheet.over((int) mouseX, (int) mouseY, listX, listY, listW, listH)) {
            return false;
        }
        int before = scroll;
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, page.past().size() - 1));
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
