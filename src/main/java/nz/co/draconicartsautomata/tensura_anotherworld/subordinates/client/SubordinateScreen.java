package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.client;

import com.mojang.blaze3d.platform.Window;
import nz.co.draconicartsautomata.esicore.client.CharacterStyle;
import nz.co.draconicartsautomata.esicore.client.LacquerButton;
import nz.co.draconicartsautomata.esicore.client.Layout;
import nz.co.draconicartsautomata.esicore.client.Layouts;
import nz.co.draconicartsautomata.esicore.client.Sheet;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Command;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.SubordinatePayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.SubordinateView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * A subordinate's screen (sneak-right-click it, or Open on the Subordinates tab), in the Character screen's style and
 * at its scale. Left, its skills with their mastery: on / off for those that toggle, + to put one in the preset shown.
 * "Gift a skill" turns that card to the skills its master could give it. Right, its orders (follow, stay, guard, patrol; its stance), its presets (the arrows go through them, Use makes one the
 * active one) with their slots (mode, empty), and how near it is to the skills it can grow into. The header says what it
 * is and whether it is fed. What it fights with is its active preset's slots. Laid out by {@code layouts/subordinate_screen.json}.
 */
public class SubordinateScreen extends Screen {
    private static final ResourceLocation LAYOUT = ResourceLocation.fromNamespaceAndPath(Subordinates.MOD_ID, "subordinate_screen");
    private static final String S = "screen.tensura_anotherworld.subordinates.";
    private static final Command[] PLACES = {Command.FOLLOW, Command.STAY, Command.GUARD, Command.PATROL};
    private static final Command[] STANCES = {Command.PASSIVE, Command.NEUTRAL, Command.PROTECT, Command.AGGRESSIVE};
    private SubordinateView view;
    private final @Nullable Screen parent;
    /** The preset shown (the active one when opened). */
    private int shown;
    private int scroll;
    /** The left card shows the skills to give; the one pressed once already (pressed again, it is given). */
    private boolean giving;
    private String sure = "";
    private final Sheet sheet = new Sheet();
    private CharacterStyle style = CharacterStyle.get();
    private int accent;
    /** GUI pixels to the screen's own: 1 unless the panel had to be drawn smaller. */
    private float scale = 1;
    /** The skill list's window. */
    private int listX, listY, listW, listH;

    SubordinateScreen(SubordinateView view, @Nullable Screen parent) {
        super(Component.literal(view.name()));
        this.view = view;
        this.parent = parent;
        this.shown = view.active();
    }

    String id() {
        return view.id();
    }

    void update(SubordinateView v) {
        view = v;
        rebuildWidgets();
    }

    private void send(String action, String arg) {
        PacketDistributor.sendToServer(new SubordinatePayloads.Act(view.id(), action, arg, shown));
    }

    /** The largest whole-pixel scale at or under the GUI scale the panel fits at, as a factor of it (as the Character screen's). */
    private float fitScale(int needW, int needH) {
        Window win = minecraft.getWindow();
        int gui = Math.max(1, (int) Math.round(win.getGuiScale())), e = gui;
        while (e > 1 && (win.getWidth() / e < needW || win.getHeight() / e < needH)) e--;
        float fit = Math.min(1, Math.min((float) win.getWidth() / e / needW, (float) win.getHeight() / e / needH));
        return (float) e / gui * fit;
    }

    // ---- laying it out ----------------------------------------------------------------------------------------------

    @Override
    protected void init() {
        sheet.clear();
        style = CharacterStyle.get();
        CharacterStyle s = style;
        CharacterStyle.Look look = CharacterStyle.look();
        Layout l = Layouts.get(LAYOUT);
        accent = l.colour("accent", 0xFFF0B46A) & 0xFFFFFF;
        int fw = l.i("frame.w", 600), fh = l.i("frame.h", 330), margin = look.i("frame.margin", 4);
        scale = fitScale(fw + 2 * margin, fh + 2 * margin);
        int fx = ((int) Math.floor(width / scale) - fw) / 2, fy = ((int) Math.floor(height / scale) - fh) / 2;
        int padX = 1 + look.i("frame.pad_x", 11), padY = 1 + look.i("frame.pad_y", 9), inset = look.i("frame.line_inset", 4);
        int x = fx + padX, y = fy + padY, w = fw - 2 * padX, bottom = fy + fh - padY, headH = look.i("header.h", 20);
        sheet.add((g, mx, my) -> s.frame(g, fx, fy, fw, fh, inset));
        layHeader(x, y, w, look.colour("header.title_colour", s.heading));
        sheet.add((g, mx, my) -> s.rule(g, x, y + headH, w));
        int top = y + headH + 1 + look.i("header.below", 7), footY = bottom - 9, end = footY - 4;
        view.message().ifPresent(m -> {
            Component full = Component.translatable(m.key(), m.args().toArray()), fitted = CharacterStyle.fit(font, full, w);
            sheet.add((g, mx, my) -> s.text(g, font, fitted, x, footY, m.ok() ? s.good : s.warn));
            if (fitted != full) sheet.tip(x, footY, w, 10, List.of(full));
        });
        int leftW = l.i("skills.w", 236), rx = x + leftW + s.gap, rw = w - leftW - s.gap;
        laySkills(l, x, top, leftW, end - top);
        int ordersH = l.i("orders.h", 65), presetsH = l.i("presets.h", 78);
        layOrders(l, rx, top, rw, ordersH);
        layPresets(l, rx, top + ordersH + s.gap, rw, presetsH);
        int nextY = top + ordersH + presetsH + 2 * s.gap;
        layNext(l, rx, nextY, rw, end - nextY);
    }

    /** Its name, what it is, and whether it is fed. */
    private void layHeader(int x, int y, int w, int titleColour) {
        CharacterStyle s = style;
        int ty = y + 3, nameW = Math.min(font.width(title), w / 3);
        Component name = CharacterStyle.fit(font, title, nameW);
        Component line = view.line().isEmpty() ? Component.translatable(S + "no_line")
                : Component.translatable(S + "line", Component.translatable("tensura_anotherworld.subordinates.line." + view.line()));
        Component who = Component.translatable(S + "who", view.race(), line, String.format(Locale.ROOT, "%,.0f", view.ep()));
        SubordinateView.Meal m = view.meal();
        Component state = Component.translatable(S + (m.hungry() ? "hungry" : "fed"));
        ResourceLocation food = m.food().isEmpty() ? null : ResourceLocation.tryParse(m.food());
        Component meal = food == null || m.since() < 0 ? Component.translatable(S + "no_meal", state)
                : Component.translatable(S + "last_meal", state, BuiltInRegistries.ITEM.get(food).getDescription(), String.format(Locale.ROOT, "%.1f", m.since() / 1000.0));
        int right = x + w, chipW = s.chipWidth(font, state), whoX = x + nameW + 8;
        Component whoFit = CharacterStyle.fit(font, who, right - chipW - 8 - whoX);
        sheet.add((g, mx, my) -> {
            s.text(g, font, name, x, ty, titleColour);
            s.text(g, font, whoFit, whoX, ty, s.secondary);
            s.chip(g, font, right - chipW, y, state, m.hungry() ? s.warn : s.cardEdge, m.hungry() ? s.warn : s.good);
        });
        List<Component> tip = new ArrayList<>(List.of(meal));
        if (view.foodChain()) tip.add(Component.translatable(S + "food_chain"));
        sheet.tip(right - chipW, y, chipW, s.chipHeight(), tip);
        if (whoFit != who) sheet.tip(whoX, y, right - chipW - 8 - whoX, 14, List.of(who));
    }

    private void heading(String key, int x, int y) {
        Component c = Component.translatable(S + key);
        CharacterStyle s = style;
        sheet.add((g, mx, my) -> s.text(g, font, c, x, y, s.heading));
    }

    private void laySkills(Layout l, int x, int y, int w, int h) {
        CharacterStyle s = style;
        int left = x + s.padX, inner = w - 2 * s.padX, rowH = l.i("skills.row_h", 15), bh = 13, addW = 14, onW = l.i("skills.toggle_w", 26), masteryW = 34;
        sheet.add((g, mx, my) -> s.card(g, x, y, w, h));
        heading(giving ? "gifts" : "skills", left, y + s.padY);
        Component turn = Component.translatable(S + (giving ? "gifts.back" : "gifts.open"));
        int turnW = Math.min(inner / 2, font.width(turn) + 12), turnX = left + inner - turnW;
        addRenderableWidget(LacquerButton.plain(s, turn, b -> {
            giving = !giving;
            sure = "";
            scroll = 0;
            rebuildWidgets();
        }, turnX, y + s.padY - 3, turnW, 14));
        if (!giving) sheet.tip(turnX, y + s.padY - 3, turnW, 14, List.of(Component.translatable(S + "gifts.open.tip", view.giving().given(), view.giving().most())));
        listX = x;
        listY = y + s.padY + 14;
        listW = w;
        listH = y + h - s.padY - listY;
        if (giving) {
            layGifts(l, x, left, w, inner);
            return;
        }
        List<SubordinateView.SkillRow> skills = view.skills();
        if (skills.isEmpty()) {
            Component none = Component.translatable(S + "no_skills");
            sheet.add((g, mx, my) -> s.text(g, font, none, left, listY, s.muted));
            return;
        }
        int rows = Math.max(1, listH / rowH);
        scroll = Mth.clamp(scroll, 0, Math.max(0, skills.size() - rows));
        int addX = left + inner - 4 - addW, onX = addX - 3 - onW, masteryRight = onX - 6, nameW = masteryRight - masteryW - left;
        for (int i = 0; i < rows && scroll + i < skills.size(); i++) {
            SubordinateView.SkillRow r = skills.get(scroll + i);
            int ry = listY + i * rowH, ty = ry + (rowH - 8) / 2;
            Component name = CharacterStyle.fit(font, r.name(), r.learning() ? nameW - 10 : nameW);
            boolean mastered = r.maxMastery() > 0 && r.mastery() >= r.maxMastery();
            Component mastery = r.learning() ? Component.translatable(S + "learning")
                    : Component.literal(r.maxMastery() <= 0 ? "" : String.format(Locale.ROOT, "%.0f%%", 100 * Math.min(1, r.mastery() / r.maxMastery())));
            sheet.add((g, mx, my) -> {
                if (Sheet.over(mx, my, left, ry, inner - 4, rowH)) g.fill(left, ry, left + inner - 4, ry + rowH, s.well);
                s.text(g, font, name, left + 2, ty, r.learning() ? s.muted : s.text);
                s.textRight(g, font, mastery, masteryRight, ty, r.learning() ? s.muted : mastered ? 0xFF000000 | accent : s.secondary);
            });
            if (name != r.name()) sheet.tip(left, ry, nameW, rowH, List.of(r.name()));
            if (r.toggleable()) {
                addRenderableWidget(LacquerButton.plain(s, Component.translatable(S + (r.on() ? "on" : "off")), b -> send("toggle", r.id()),
                        onX, ry + 1, onW, bh).labelColour(r.on() ? s.good : s.muted));
            }
            LacquerButton add = LacquerButton.plain(s, Component.literal("+"), b -> send("slot", r.id()), addX, ry + 1, addW, bh);
            add.active = !r.learning();
            addRenderableWidget(add);
            sheet.tip(addX, ry + 1, addW, bh, List.of(Component.translatable(S + "add_to_preset")));
        }
        int first = scroll, total = skills.size();
        sheet.add((g, mx, my) -> s.scrollbar(g, x + w - 4, listY, rows * rowH, first, rows, total));
    }

    /** The skills its master could give it, each with its cost and a button that asks once more before it gives. */
    private void layGifts(Layout l, int x, int left, int w, int inner) {
        CharacterStyle s = style;
        int rowH = l.i("skills.row_h", 15), giveW = l.i("skills.give_w", 38), giveX = left + inner - 4 - giveW, costRight = giveX - 6, nameW = costRight - 58 - left;
        SubordinateView.Giving g0 = view.giving();
        Component count = Component.translatable(S + "gifts.count", g0.given(), g0.most());
        sheet.add((g, mx, my) -> s.text(g, font, count, left + 2, listY, s.secondary));
        int top = listY + 12, rows = Math.max(1, (listH - 12) / rowH);
        List<SubordinateView.GiftRow> offers = g0.offers();
        if (offers.isEmpty()) {
            List<FormattedCharSequence> none = font.split(Component.translatable(S + "gifts.none"), inner - 6);
            sheet.add((g, mx, my) -> {
                for (int i = 0; i < none.size(); i++) g.drawString(font, none.get(i), left + 2, top + i * 10, s.muted, false);
            });
            return;
        }
        scroll = Mth.clamp(scroll, 0, Math.max(0, offers.size() - rows));
        for (int i = 0; i < rows && scroll + i < offers.size(); i++) {
            SubordinateView.GiftRow o = offers.get(scroll + i);
            boolean can = o.refusal().isEmpty(), asked = sure.equals(o.id());
            int ry = top + i * rowH, ty = ry + (rowH - 8) / 2;
            Component name = CharacterStyle.fit(font, o.name(), nameW);
            Component cost = Component.literal(String.format(Locale.ROOT, "%,.0f", o.cost()));
            sheet.add((g, mx, my) -> {
                if (Sheet.over(mx, my, left, ry, inner - 4, rowH)) g.fill(left, ry, left + inner - 4, ry + rowH, s.well);
                s.text(g, font, name, left + 2, ty, can ? s.text : s.muted);
                s.textRight(g, font, cost, costRight, ty, can ? s.value : s.muted);
            });
            Component label = Component.translatable(S + (asked ? "gifts.sure" : "gifts.give"));
            LacquerButton give = asked ? LacquerButton.accent(s, accent, label, b -> {
                sure = "";
                send("gift", o.id());
            }, giveX, ry + 1, giveW, 13) : LacquerButton.plain(s, label, b -> {
                sure = o.id();
                rebuildWidgets();
            }, giveX, ry + 1, giveW, 13);
            give.active = can;
            addRenderableWidget(give);
            List<Component> tip = new ArrayList<>(List.of(o.name(), Component.translatable(S + "gifts.cost", cost)));
            tip.add(can ? Component.translatable(S + "gifts.weight") : Component.translatable("message.tensura_anotherworld.subordinates.gift." + o.refusal(),
                    view.name(), o.name(), String.format(Locale.ROOT, "%,.0f", o.refusal().equals("too_weak") ? o.needed() : o.cost())));
            sheet.tip(left, ry, inner - 4, rowH, tip);
        }
        int first = scroll;
        sheet.add((g, mx, my) -> s.scrollbar(g, x + w - 4, top, rows * rowH, first, rows, offers.size()));
    }

    /** Where it should be (the one it does now lit; pressed again, guard and patrol take the new place) and its stance. */
    private void layOrders(Layout l, int x, int y, int w, int h) {
        CharacterStyle s = style;
        int left = x + s.padX, inner = w - 2 * s.padX, bh = l.i("orders.button_h", 17), bw = (inner - 9) / 4, rowY = y + s.padY + 13;
        SubordinateView.Doing d = view.doing();
        sheet.add((g, mx, my) -> s.card(g, x, y, w, h));
        heading("orders", left, y + s.padY);
        Component now = d.stops() > 0 ? Component.translatable(S + "doing.patrol_stops", d.stops()) : Component.translatable(S + "doing." + d.doing());
        sheet.add((g, mx, my) -> s.textRight(g, font, now, left + inner, y + s.padY, s.secondary));
        for (int i = 0; i < 4; i++) {
            Command place = PLACES[i], stance = STANCES[i];
            int bx = left + i * (bw + 3);
            Component placeName = Component.translatable(S + "do." + place.id()), stanceName = Component.translatable(S + "do." + stance.id());
            addRenderableWidget(place.id().equals(d.doing()) ? LacquerButton.accent(s, accent, placeName, b -> send("order", place.id()), bx, rowY, bw, bh)
                    : LacquerButton.plain(s, placeName, b -> send("order", place.id()), bx, rowY, bw, bh));
            sheet.tip(bx, rowY, bw, bh, List.of(placeName, Component.translatable(S + "do." + place.id() + ".tip")));
            addRenderableWidget(LacquerButton.toggle(s, accent, stance.id().equals(d.stance()), stanceName, b -> send("order", stance.id()), bx, rowY + bh + 3, bw, bh));
            sheet.tip(bx, rowY + bh + 3, bw, bh, List.of(stanceName, Component.translatable(S + "do." + stance.id() + ".tip")));
        }
    }

    private void layPresets(Layout l, int x, int y, int w, int h) {
        CharacterStyle s = style;
        int left = x + s.padX, inner = w - 2 * s.padX, rowH = l.i("presets.row_h", 15), bh = 16, arrowW = 16, useW = l.i("presets.use_w", 92);
        sheet.add((g, mx, my) -> s.card(g, x, y, w, h));
        if (view.presets().isEmpty()) return;
        int count = view.presets().size(), by = y + s.padY - 1;
        shown = Mth.clamp(shown, 0, count - 1);
        boolean active = shown == view.active();
        SubordinateView.Preset p = view.presets().get(shown);
        int useX = left + inner - useW, nextX = useX - 6 - arrowW, nameX = left + arrowW, nameW = nextX - nameX;
        // Until it is renamed, a preset is called "Preset 1" already.
        Component title = p.name().equals("Preset " + (shown + 1)) ? Component.literal(p.name()) : Component.translatable(S + "preset_order", shown + 1, p.name());
        Component name = CharacterStyle.fit(font, title, nameW - 6);
        sheet.add((g, mx, my) -> s.textCentred(g, font, name, nameX + nameW / 2, by + 4, active ? s.value : s.secondary));
        addRenderableWidget(LacquerButton.plain(s, Component.literal("<"), b -> turn(-1), left, by, arrowW, bh));
        addRenderableWidget(LacquerButton.plain(s, Component.literal(">"), b -> turn(1), nextX, by, arrowW, bh));
        LacquerButton use = active ? LacquerButton.plain(s, Component.translatable(S + "in_use"), b -> { }, useX, by, useW, bh)
                : LacquerButton.accent(s, accent, Component.translatable(S + "use"), b -> send("activate", ""), useX, by, useW, bh);
        use.active = !active;
        addRenderableWidget(use);
        int slotsY = by + bh + 4, clearX = left + inner - 14, modeX = clearX - 3 - 14;
        for (int j = 0; j < p.slots().size() && slotsY + (j + 1) * rowH <= y + h; j++) {
            SubordinateView.Slot slot = p.slots().get(j);
            int ry = slotsY + j * rowH;
            String arg = String.valueOf(j);
            Component full = slot.empty() ? Component.translatable(S + "empty_slot", j + 1) : Component.translatable(S + "slot", j + 1, slot.name(), slot.modeName());
            int textW = slot.empty() ? inner : modeX - 6 - left;
            Component label = CharacterStyle.fit(font, full, textW);
            sheet.add((g, mx, my) -> s.text(g, font, label, left, ry + 3, slot.empty() ? s.muted : s.text));
            if (label != full) sheet.tip(left, ry, textW, rowH, List.of(full));
            if (slot.empty()) continue;
            addRenderableWidget(LacquerButton.plain(s, Component.literal(String.valueOf(slot.mode() + 1)), b -> send("mode", arg), modeX, ry, 14, 13));
            sheet.tip(modeX, ry, 14, 13, List.of(Component.translatable(S + "next_mode")));
            addRenderableWidget(LacquerButton.plain(s, Component.literal("x"), b -> send("clear", arg), clearX, ry, 14, 13));
            sheet.tip(clearX, ry, 14, 13, List.of(Component.translatable(S + "clear_slot")));
        }
    }

    private void turn(int by) {
        shown = Math.floorMod(shown + by, view.presets().size());
        rebuildWidgets();
    }

    /** The skills it is nearest to growing into: a bar each, labelled with the need furthest from done. */
    private void layNext(Layout l, int x, int y, int w, int h) {
        CharacterStyle s = style;
        int left = x + s.padX, inner = w - 2 * s.padX, rowH = l.i("next.row_h", 13), nameW = l.i("next.name_w", 116), barW = l.i("next.bar_w", 60);
        sheet.add((g, mx, my) -> s.card(g, x, y, w, h));
        heading("next", left, y + s.padY);
        int rowsY = y + s.padY + 14, rows = (y + h - s.padY - rowsY) / rowH;
        if (view.next().isEmpty()) {
            Component none = Component.translatable(S + "nothing_next");
            sheet.add((g, mx, my) -> s.text(g, font, none, left, rowsY, s.muted));
        }
        for (int i = 0; i < rows && i < view.next().size(); i++) {
            SubordinateView.NextRow n = view.next().get(i);
            int ry = rowsY + i * rowH, barX = left + nameW, detailX = barX + barW + 8, detailW = left + inner - detailX;
            boolean gated = n.gate().isPresent() && !n.gateMet();
            Component detail = n.needs().stream().min(Comparator.comparingDouble(SubordinateScreen::done)).map(SubordinateScreen::need).orElse(Component.empty());
            if (n.gate().isPresent() && (gated || n.needs().isEmpty())) detail = n.gate().get();
            Component name = CharacterStyle.fit(font, n.name(), nameW - 6), said = CharacterStyle.fit(font, detail, detailW);
            sheet.add((g, mx, my) -> {
                s.text(g, font, name, left, ry, gated ? s.muted : s.text);
                s.bar(g, barX, ry, barW, 7, n.fraction(), s.well, s.wellEdge, s.accentEdge(0xFF000000 | accent));
                s.text(g, font, said, detailX, ry, gated ? s.warn : s.secondary);
            });
            List<Component> tip = new ArrayList<>(List.of(n.name()));
            n.needs().forEach(need -> tip.add(need(need)));
            n.gate().ifPresent(tip::add);
            sheet.tip(left, ry - 2, inner, rowH, tip);
        }
    }

    private static Component need(SubordinateView.Need n) {
        return Component.translatable(S + "need", Component.translatable("tensura_anotherworld.subordinates.stat." + n.stat()),
                String.format(Locale.ROOT, "%,.0f", n.have()), String.format(Locale.ROOT, "%,.0f", n.need()));
    }

    /** How done one need is, 0..1. */
    private static double done(SubordinateView.Need n) {
        return n.need() <= 0 ? 1 : Math.min(1, n.have() / n.need());
    }

    // ---- drawing, and input mapped to the screen's own pixels ----------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        int mx = (int) Math.floor(mouseX / scale), my = (int) Math.floor(mouseY / scale);
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1);
        sheet.draw(g, mx, my);
        for (Renderable r : renderables) r.render(g, mx, my, partialTick);
        List<Component> tip = sheet.tooltip(mx, my);
        if (!tip.isEmpty()) {
            int vw = (int) Math.floor(width / scale), vh = (int) Math.floor(height / scale);
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (Component c : tip) lines.addAll(font.split(c, 200));
            g.renderTooltip(font, lines, (sw, sh, x, y, w, h) -> new Vector2i(x + 12 + w + 4 > vw ? Math.max(4, x - 16 - w) : x + 12,
                    Math.max(4, Math.min(y - 12, vh - h - 4))), mx, my);
        }
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(mouseX / scale, mouseY / scale, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(mouseX / scale, mouseY / scale, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return super.mouseDragged(mouseX / scale, mouseY / scale, button, dragX / scale, dragY / scale);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double x = mouseX / scale, y = mouseY / scale;
        if (Sheet.over((int) x, (int) y, listX, listY, listW, listH)) {
            int before = scroll;
            scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
            if (scroll != before) rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        if (minecraft != null && parent != null) minecraft.setScreen(parent);
        else super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
