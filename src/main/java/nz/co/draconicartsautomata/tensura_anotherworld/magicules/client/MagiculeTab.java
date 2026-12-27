package nz.co.draconicartsautomata.tensura_anotherworld.magicules.client;

import nz.co.draconicartsautomata.esicore.client.CharacterScreen;
import nz.co.draconicartsautomata.esicore.client.CharacterStyle;
import nz.co.draconicartsautomata.esicore.client.CharacterTab;
import nz.co.draconicartsautomata.esicore.client.LacquerButton;
import nz.co.draconicartsautomata.esicore.client.Layout;
import nz.co.draconicartsautomata.esicore.client.Layouts;
import nz.co.draconicartsautomata.esicore.client.Sheet;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.network.MagiculePayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.network.MagiculeView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The Magicules page of the Character screen (the "SlimePack Screens" canvas): a card of where the player stands - the
 * density machines and conversions use (a bar to the next change), the chunk's magicules of its most, what creatures
 * add and the land's own, Measure here - and what changes here: each conversion with its blocks drawn, its chance a
 * check or the density it still needs (the list scrolls). Laid out by {@code layouts/magicules_page.json}.
 */
public class MagiculeTab implements CharacterTab {
    private static final ResourceLocation LAYOUT = ResourceLocation.fromNamespaceAndPath(Magicules.MOD_ID, "magicules_page");
    private static final String K = "tensura_anotherworld.tab.";
    private static MagiculeView view;
    private final Sheet sheet = new Sheet();
    private int scroll;
    private int listX, listY, listW, listH;

    public static void receive(MagiculeView v) {
        view = v;
        CharacterScreen.refreshOpen();
    }

    @Override
    public Component title() {
        return Component.translatable("tensura_anotherworld.tab");
    }

    @Override
    public Optional<ResourceLocation> icon() {
        return Optional.of(ResourceLocation.fromNamespaceAndPath(Magicules.MOD_ID, "character/icon_magicules"));
    }

    @Override
    public int accent() {
        return Layouts.get(LAYOUT).colour("accent", 0xFF5FE3E8) & 0xFFFFFF;
    }

    @Override
    public Optional<Component> subtitle(Player player) {
        return view == null ? Optional.empty() : Optional.of(Component.translatable(K + "subtitle", fmt(view.density())));
    }

    @Override
    public boolean card() {
        return false;
    }

    @Override
    public void opened() {
        PacketDistributor.sendToServer(new MagiculePayloads.Request());
    }

    @Override
    public void init(CharacterScreen screen, int x, int y, int w, int h) {
        sheet.clear();
        CharacterStyle s = screen.style();
        Font font = Minecraft.getInstance().font;
        Layout l = Layouts.get(LAYOUT);
        int leftW = l.i("here.w", 200);
        layHere(screen, s, font, x, y, leftW, h);
        layChanges(s, font, x + leftW + s.gap, y, w - leftW - s.gap, h);
    }

    /** Where the player stands: density, the chunk, what creatures add, the land's own; Measure here. */
    private void layHere(CharacterScreen screen, CharacterStyle s, Font font, int x, int y, int w, int h) {
        int left = x + s.padX, inner = w - 2 * s.padX, accent = 0xFF000000 | accent();
        Component heading = Component.translatable(K + "here_heading");
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, heading, left, y + s.padY, s.heading);
        });
        screen.add(LacquerButton.plain(s, Component.translatable(K + "measure"), b -> opened(), left, y + h - s.padY - 20, inner, 20));
        if (view == null) {
            Component loading = Component.translatable(K + "loading");
            sheet.add((g, mx, my) -> s.wrapped(g, font, loading, left, y + s.padY + s.line + 4, inner, s.muted));
            return;
        }
        double density = view.density();
        // the next change: the least density a conversion still waits for
        Optional<Double> nextAt = view.conversions().stream().map(MagiculeView.Conversion::minDensity).filter(d -> d > density).min(Double::compare);
        double toNext = nextAt.map(n -> density / n).orElse(1.0);
        Component next = nextAt.map(n -> Component.translatable(K + "next_change", fmt(n)))
                .orElse(Component.translatable(view.conversions().isEmpty() ? K + "no_changes" : K + "all_changes"));
        Component[][] chunk = {
                {Component.translatable(K + "chunk_label"), Component.literal(view.chunkX() + ", " + view.chunkZ())},
                {Component.translatable(K + "magicules_label"), Component.literal(fmt(view.current()) + " / " + fmt(view.max()))}};
        Component[][] sources = {
                {Component.translatable(K + "creatures_label"), Component.literal(fmt(view.saturation()))},
                {Component.translatable(K + "land_label"), Component.literal(fmt(Math.max(0, view.base() - view.saturation())))}};
        Component births = view.birthsFrom() <= 0 ? Component.empty() : view.forBirths() >= view.birthsFrom() ? Component.translatable(K + "births_here")
                : Component.translatable(K + "births_from", fmt(view.birthsFrom()));
        int birthsColour = view.forBirths() >= view.birthsFrom() ? s.text : s.muted;
        double share = view.max() <= 0 ? 0 : view.current() / view.max();
        Component densityLabel = Component.translatable(K + "density_label");
        Component densityValue = Component.literal(fmt(density));
        sheet.add((g, mx, my) -> {
            int ry = y + s.padY + s.line + 4;
            s.text(g, font, densityLabel, left, ry, s.text);
            s.textRight(g, font, densityValue, left + inner, ry, s.value);
            s.bar(g, left, ry + 11, inner, 4, toNext, s.well, s.rule, accent);
            s.text(g, font, CharacterStyle.fit(font, next, inner), left, ry + 18, s.muted);
            ry += 34;
            for (Component[] r : chunk) {
                s.text(g, font, r[0], left, ry, s.text);
                s.textRight(g, font, r[1], left + inner, ry, s.value);
                ry += s.line;
            }
            s.meter(g, left, ry, inner, 2, share, s.rule, s.accentEdge(accent));
            ry += 6;
            for (Component[] r : sources) {
                s.text(g, font, r[0], left, ry, s.text);
                s.textRight(g, font, r[1], left + inner, ry, s.value);
                ry += s.line;
            }
            s.wrapped(g, font, births, left, ry + 4, inner, birthsColour);
        });
    }

    /** What changes here: each conversion's blocks, names, and what it absorbs or the density it needs. */
    private void layChanges(CharacterStyle s, Font font, int x, int y, int w, int h) {
        int left = x + s.padX, inner = w - 2 * s.padX, rowH = 22;
        Component heading = Component.translatable(K + "here");
        Component note = Component.translatable(K + "changes_note");
        int noteH = CharacterStyle.wrappedHeight(font, note, inner);
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, heading, left, y + s.padY, s.heading);
            s.wrapped(g, font, note, left, y + h - s.padY - noteH + 1, inner, s.muted);
        });
        if (view == null) return;
        listX = x;
        listY = y + s.padY + s.line + 3;
        listW = w;
        listH = y + h - s.padY - noteH - 3 - listY;
        int visible = Math.max(1, listH / rowH);
        List<MagiculeView.Conversion> all = view.conversions();
        scroll = Mth.clamp(scroll, 0, Math.max(0, all.size() - visible));
        if (all.isEmpty()) {
            Component none = Component.translatable(K + "no_changes");
            sheet.add((g, mx, my) -> s.text(g, font, none, left, listY + 4, s.muted));
            return;
        }
        for (int i = 0; i < visible && scroll + i < all.size(); i++) {
            MagiculeView.Conversion c = all.get(scroll + i);
            boolean on = c.perMinute() > 0;
            int ry = listY + i * rowH;
            ItemStack from = icon(c.from()), to = icon(c.to());
            Component pair = Component.translatable(K + "conversion.pair", blockName(c.from()), blockName(c.to()));
            Component value = on ? Component.translatable(K + "conversion.chance", fmt(c.perMinute()), fmt(c.absorbs()))
                    : Component.translatable(K + "conversion.needs", fmt(c.minDensity()));
            int textX = left + 52, textW = inner - 52 - font.width(value) - 10;
            Component fitted = CharacterStyle.fit(font, pair, textW);
            sheet.add((g, mx, my) -> {
                s.mark(g, left, ry + (rowH - 5) / 2, on, on ? s.good : s.muted);
                if (!from.isEmpty()) g.renderItem(from, left + 9, ry + (rowH - 16) / 2);
                s.chevron(g, left + 28, ry + (rowH - 5) / 2, s.muted);
                if (!to.isEmpty()) g.renderItem(to, left + 34, ry + (rowH - 16) / 2);
                s.text(g, font, fitted, textX, ry + (rowH - 8) / 2, on ? s.text : s.secondary);
                s.textRight(g, font, value, left + inner - 4, ry + (rowH - 8) / 2, on ? s.good : s.muted);
                s.rule(g, left, ry + rowH - 1, inner - 4);
            });
            if (fitted != pair) sheet.tip(textX, ry, textW, rowH, List.of(pair));
        }
        int total = all.size(), first = scroll;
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

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%,.0f", v);
    }

    /** A block's item to draw, a {@code #tag}'s first block for the tag (blocks without an item: none). */
    private static ItemStack icon(String id) {
        if (id.startsWith("#")) {
            return tag(id).flatMap(BuiltInRegistries.BLOCK::getTag).filter(t -> t.size() > 0)
                    .map(t -> new ItemStack(t.get(0).value().asItem())).orElse(ItemStack.EMPTY);
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? ItemStack.EMPTY : BuiltInRegistries.BLOCK.getOptional(rl).map(b -> new ItemStack(b.asItem())).orElse(ItemStack.EMPTY);
    }

    private static Optional<TagKey<Block>> tag(String id) {
        return Optional.ofNullable(ResourceLocation.tryParse(id.substring(1))).map(rl -> TagKey.create(Registries.BLOCK, rl));
    }

    /** A block's name; a {@code #tag}'s own name if a language file has one, else its path in words. */
    private static Component blockName(String id) {
        if (id.startsWith("#")) {
            return tag(id).<Component>map(t -> Component.translatableWithFallback(Tags.getTagTranslationKey(t), t.location().getPath().replace('_', ' ').replace('/', ' ')))
                    .orElse(Component.literal(id));
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Component.literal(id)
                : BuiltInRegistries.BLOCK.getOptional(rl).map(b -> b.getName()).orElse(Component.literal(id));
    }
}
