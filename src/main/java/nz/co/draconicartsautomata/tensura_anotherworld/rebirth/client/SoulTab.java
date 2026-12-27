package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.client;

import nz.co.draconicartsautomata.esicore.client.CharacterScreen;
import nz.co.draconicartsautomata.esicore.client.CharacterStyle;
import nz.co.draconicartsautomata.esicore.client.CharacterTab;
import nz.co.draconicartsautomata.esicore.client.LacquerButton;
import nz.co.draconicartsautomata.esicore.client.Layout;
import nz.co.draconicartsautomata.esicore.client.Layouts;
import nz.co.draconicartsautomata.esicore.client.Sheet;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.RebirthConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.Rebirth;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.network.SoulPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.network.SoulView;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.tensura.TensuraBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The Soul page of the Character screen (the "SlimePack Screens" canvas): a card with the soul's grade, what it gives in
 * every life and Ascend (a second press confirms); beside each other below, what the next grade asks - this life's EP
 * and the kills, each a mark and a bar - and the skills carried through rebirth, each kept or released (the list
 * scrolls). Laid out by {@code layouts/soul_page.json}.
 */
public class SoulTab implements CharacterTab {
    private static final ResourceLocation LAYOUT = ResourceLocation.fromNamespaceAndPath(Rebirth.MOD_ID, "soul_page");
    private static final String K = "screen.tensura_anotherworld.rebirth.";
    /** Latest view from the server (null until the first answer). */
    private static SoulView view;
    private final Sheet sheet = new Sheet();
    private int scroll;
    private boolean armed;
    /** The skills list's window (page coordinates), for the wheel. */
    private int listX, listY, listW, listH;

    /** A view arrived: keep it and lay the open screen out again. */
    public static void receive(SoulView v) {
        view = v;
        CharacterScreen.refreshOpen();
    }

    @Override
    public Component title() {
        return Component.translatable(K + "tab");
    }

    @Override
    public Optional<ResourceLocation> icon() {
        return Optional.of(ResourceLocation.fromNamespaceAndPath(Rebirth.MOD_ID, "character/icon_soul"));
    }

    @Override
    public int accent() {
        return Layouts.get(LAYOUT).colour("accent", 0xFFC2A6FF) & 0xFFFFFF;
    }

    @Override
    public Optional<Component> subtitle(Player player) {
        return view == null ? Optional.empty() : Optional.of(Component.translatable(K + "subtitle", view.grade()));
    }

    @Override
    public boolean card() {
        return false;
    }

    @Override
    public void opened() {
        armed = false;
        PacketDistributor.sendToServer(new SoulPayloads.Action("refresh", ""));
    }

    private static long lockedCount() {
        return view.skills().stream().filter(SoulView.SkillRow::locked).count();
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
        int accent = accent(), gradeH = l.i("grade.h", 46), bw = l.i("ascend.w", 90), bh = l.i("ascend.h", 20);
        // the grade: what it gives, Ascend
        int textW = w - 2 * s.padX - (view.next().isPresent() ? bw + 8 : 0);
        Component heading = Component.translatable(K + "grade", view.grade());
        Component bonus = Component.translatable(K + "bonus", String.format(Locale.ROOT, "%.0f", view.bonus() * 100));
        Optional<Component> said = view.message().map(m -> Component.translatable(m.key(),
                m.args().stream().map(arg -> arg.indexOf(':') < 0 ? arg : TensuraBridge.skillName(arg)).toArray()));   // a skill by its name, not its code
        Component third = said.orElseGet(() -> view.next().isPresent() ? Component.translatable(K + "ascend_note")
                : Component.translatable("message.tensura_anotherworld.top"));
        int thirdColour = view.message().map(m -> m.ok() ? s.good : s.warn).orElse(view.next().isPresent() ? s.muted : s.good);
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, gradeH);
            s.text(g, font, CharacterStyle.fit(font, heading, textW), x + s.padX, y + s.padY, s.heading);
            s.text(g, font, CharacterStyle.fit(font, bonus, textW), x + s.padX, y + s.padY + s.line, s.secondary);
            s.text(g, font, CharacterStyle.fit(font, third, textW), x + s.padX, y + s.padY + 2 * s.line, thirdColour);
        });
        if (font.width(third) > textW) sheet.tip(x, y, w - bw - 8, gradeH, List.of(third));
        view.next().ifPresent(next -> {
            LacquerButton ascend = LacquerButton.accent(s, accent, Component.translatable(K + (armed ? "confirm" : "ascend")), b -> {
                if (armed) {
                    armed = false;
                    PacketDistributor.sendToServer(new SoulPayloads.Action("ascend", ""));
                } else {
                    armed = true;
                    CharacterScreen.refreshOpen();
                }
            }, x + w - s.padX - bw, y + (gradeH - bh) / 2, bw, bh);
            if (armed) ascend.labelColour(s.warn);
            ascend.active = next.ready();
            if (!next.ready()) sheet.tip(ascend.getX(), ascend.getY(), bw, bh, List.of(Component.translatable(K + "not_ready")));
            screen.add(ascend);
        });
        int top = y + gradeH + s.gap, colH = h - gradeH - s.gap, colW = (w - s.gap) / 2;
        layNext(s, font, x, top, colW, colH, accent);
        laySkills(screen, s, font, x + colW + s.gap, top, w - colW - s.gap, colH, accent);
    }

    /** What the next grade asks: this life's EP and each kill, a mark and a bar each; the cost of keeping skills. */
    private void layNext(CharacterStyle s, Font font, int x, int y, int w, int h, int accent) {
        int left = x + s.padX, inner = w - 2 * s.padX;
        Optional<SoulView.Next> next = view.next();
        Component heading = next.map(n -> Component.translatable(K + "next", n.grade())).orElse(Component.translatable(K + "top_heading"));
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, heading, left, y + s.padY, s.heading);
        });
        if (next.isEmpty()) {
            Component top = Component.translatable("message.tensura_anotherworld.top");
            sheet.add((g, mx, my) -> s.wrapped(g, font, top, left, y + s.padY + s.line + 4, inner, s.secondary));
            return;
        }
        SoulView.Next n = next.get();
        record Need(Component label, double have, double need) {
        }
        List<Need> needs = new ArrayList<>();
        needs.add(new Need(Component.translatable(K + "ep"), n.ep(), n.minEp()));
        for (SoulView.Kill k : n.kills()) needs.add(new Need(entityName(k.entity()), k.have(), k.need()));
        Component note = Component.translatable(K + "keep_cost", Math.round(RebirthConfig.KEEP_COST.get() * 100));
        Component ready = Component.translatable(K + "ready");
        int foot = y + h - s.padY - CharacterStyle.wrappedHeight(font, note, inner) - (n.ready() ? s.line : 0);
        int ry = y + s.padY + s.line + 5, step = 20;
        for (Need need : needs) {
            if (ry + step > foot) break;
            boolean met = need.need() <= 0 || need.have() >= need.need();
            double fraction = need.need() <= 0 ? 1 : need.have() / need.need();
            Component value = Component.literal(String.format(Locale.ROOT, "%,.0f / %,.0f", need.have(), need.need()));
            int at = ry;
            sheet.add((g, mx, my) -> {
                s.mark(g, left, at + 1, met, met ? s.good : s.warn);
                s.text(g, font, CharacterStyle.fit(font, need.label(), inner - 12 - font.width(value) - 6), left + 9, at, s.text);
                s.textRight(g, font, value, left + inner, at, s.value);
                s.bar(g, left, at + 11, inner, 4, fraction, s.well, s.rule, met ? s.good : 0xFF000000 | accent);
            });
            ry += step;
        }
        sheet.add((g, mx, my) -> {
            int fy = foot;
            if (n.ready()) {
                s.text(g, font, ready, left, fy, s.good);
                fy += s.line;
            }
            s.wrapped(g, font, note, left, fy, inner, s.muted);
        });
    }

    /** The skills carried through rebirth: each kept (released with a press) or not (kept while there is room). */
    private void laySkills(CharacterScreen screen, CharacterStyle s, Font font, int x, int y, int w, int h, int accent) {
        Layout l = Layouts.get(LAYOUT);
        int left = x + s.padX, inner = w - 2 * s.padX, rowH = l.i("skills.row_h", 16), bw = l.i("skills.button_w", 52), bh = l.i("skills.button_h", 14);
        long kept = lockedCount();
        Component heading = Component.translatable(K + "carry_heading");
        Component count = Component.translatable(K + "carry_count", kept, view.locks());
        listX = x;
        listY = y + s.padY + s.line + 3;
        listW = w;
        listH = h - (listY - y) - s.padY + 2;
        int visible = Math.max(1, listH / rowH);
        scroll = Mth.clamp(scroll, 0, Math.max(0, view.skills().size() - visible));
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, heading, left, y + s.padY, s.heading);
            s.textRight(g, font, count, left + inner, y + s.padY, kept >= view.locks() ? s.warn : s.value);
        });
        if (view.skills().isEmpty()) {
            Component none = Component.translatable(K + "no_skills");
            sheet.add((g, mx, my) -> s.text(g, font, none, left, listY + 4, s.muted));
            return;
        }
        int shown = Math.min(visible, view.skills().size() - scroll), bx = left + inner - bw - 3;
        for (int i = 0; i < shown; i++) {
            SoulView.SkillRow row = view.skills().get(scroll + i);
            int ry = listY + i * rowH;
            Component name = row.learned() ? row.name() : Component.translatable(K + "forgotten", row.name());
            int colour = !row.learned() ? s.muted : row.locked() ? s.accentLight(accent) : s.text;
            Component fitted = CharacterStyle.fit(font, name, bx - left - 4);
            sheet.add((g, mx, my) -> s.text(g, font, fitted, left, ry + (rowH - 8) / 2, colour));
            if (fitted != name) sheet.tip(left, ry, bx - left, rowH, List.of(name));
            String action = row.locked() ? "unlock" : "lock";
            Component label = Component.translatable(K + action);
            LacquerButton b = row.locked()
                    ? LacquerButton.plain(s, label, btn -> PacketDistributor.sendToServer(new SoulPayloads.Action(action, row.id())), bx, ry + (rowH - bh) / 2, bw, bh)
                    : LacquerButton.accent(s, accent, label, btn -> PacketDistributor.sendToServer(new SoulPayloads.Action(action, row.id())), bx, ry + (rowH - bh) / 2, bw, bh);
            b.active = row.locked() || (row.learned() && kept < view.locks());
            screen.add(b);
        }
        int total = view.skills().size(), first = scroll;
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

    private static Component entityName(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Component.literal(id)
                : BuiltInRegistries.ENTITY_TYPE.getOptional(rl).map(t -> t.getDescription()).orElse(Component.literal(id));
    }
}
