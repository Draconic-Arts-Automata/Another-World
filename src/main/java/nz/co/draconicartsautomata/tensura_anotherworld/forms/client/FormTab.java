package nz.co.draconicartsautomata.tensura_anotherworld.forms.client;

import nz.co.draconicartsautomata.esicore.client.CharacterScreen;
import nz.co.draconicartsautomata.esicore.client.CharacterStyle;
import nz.co.draconicartsautomata.esicore.client.CharacterTab;
import nz.co.draconicartsautomata.esicore.client.LacquerButton;
import nz.co.draconicartsautomata.esicore.client.Layout;
import nz.co.draconicartsautomata.esicore.client.Layouts;
import nz.co.draconicartsautomata.esicore.client.Sheet;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.FormRules;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.network.FormPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.network.FormView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;

/**
 * The Form page of the Character screen (the "SlimePack Screens" canvas): a card of the body now - the form shown, the
 * race, the shape (true or human), transformations as chips and what holds the body (forced into a form, a shift
 * held, resting); a card choosing the shape (true form / human form, the human-form key's hint when it is bound); and
 * the shifts on offer, each taken or left (one at a time). Laid out by {@code layouts/form_page.json}.
 */
public class FormTab implements CharacterTab {
    private static final ResourceLocation LAYOUT = ResourceLocation.fromNamespaceAndPath(Forms.MOD_ID, "form_page");
    private static final String K = "screen.tensura_anotherworld.forms.";
    private static FormView view;
    private final Sheet sheet = new Sheet();

    public static void receive(FormView v) {
        view = v;
        CharacterScreen.refreshOpen();
    }

    @Override
    public Component title() {
        return Component.translatable(K + "tab");
    }

    @Override
    public Optional<ResourceLocation> icon() {
        return Optional.of(ResourceLocation.fromNamespaceAndPath(Forms.MOD_ID, "character/icon_form"));
    }

    @Override
    public int accent() {
        return Layouts.get(LAYOUT).colour("accent", 0xFF6FB6FF) & 0xFFFFFF;
    }

    @Override
    public Optional<Component> subtitle(Player player) {
        if (view == null) return Optional.empty();
        return view.race().or(() -> view.form().map(FormTab::formName));
    }

    @Override
    public boolean card() {
        return false;
    }

    @Override
    public void opened() {
        PacketDistributor.sendToServer(new FormPayloads.Request());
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
        int accent = accent(), topH = l.i("top.h", 140), colW = (w - s.gap) / 2;
        layBody(s, font, x, y, colW, topH, accent);
        layShape(screen, s, font, x + colW + s.gap, y, w - colW - s.gap, topH, accent);
        layShifts(screen, s, font, x, y + topH + s.gap, w, h - topH - s.gap, accent);
    }

    /** The body now: form, race, shape, transformations, and what holds it. */
    private void layBody(CharacterStyle s, Font font, int x, int y, int w, int h, int accent) {
        int left = x + s.padX, inner = w - 2 * s.padX;
        Component body = view.form().map(FormTab::formName).orElse(Component.translatable(K + "own_body"));
        Component race = view.race().orElse(Component.translatable(K + "none"));
        Component shape = Component.translatable(K + (view.human() ? "shape_human" : "shape_true"));
        List<Component[]> rows = List.of(new Component[]{Component.translatable(K + "body"), body},
                new Component[]{Component.translatable(K + "race_label"), race}, new Component[]{Component.translatable(K + "shape"), shape});
        Component heading = Component.translatable(K + "body_heading");
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, heading, left, y + s.padY, s.heading);
            int ry = y + s.padY + s.line + 3;
            for (Component[] r : rows) {
                s.text(g, font, r[0], left, ry, s.text);
                s.textRight(g, font, CharacterStyle.fit(font, r[1], inner - font.width(r[0]) - 8), left + inner, ry, s.value);
                ry += s.line;
            }
        });
        int cy = y + s.padY + 4 * s.line + 6;
        Component label = Component.translatable(K + "transformations_label");
        sheet.add((g, mx, my) -> s.text(g, font, label, left, cy, s.secondary));
        int chipY = cy + s.line, chipX = 0;
        if (view.transformations().isEmpty()) {
            Component none = Component.translatable(K + "none");
            sheet.add((g, mx, my) -> s.text(g, font, none, left, chipY + 3, s.muted));
        }
        for (String id : view.transformations()) {
            Component name = effectName(id);
            int cw = s.chipWidth(font, name);
            if (chipX > 0 && chipX + cw > inner) {
                break;                                                        // the rest are in the tooltip of the label
            }
            int at = left + chipX;
            sheet.add((g, mx, my) -> s.chip(g, font, at, chipY, name, s.accentEdge(accent), s.accentLight(accent)));
            chipX += cw + 3;
        }
        if (view.transformations().size() > 1) {
            sheet.tip(left, cy, inner, s.line + s.chipHeight(), view.transformations().stream().map(FormTab::effectName).toList());
        }
        // what holds the body: forced into a form, a shift held, resting
        Optional<Component> held = view.forced().map(f -> view.forcedSeconds() > 0
                ? Component.translatable(K + "forced_for", formName(f), view.forcedSeconds())
                : Component.translatable(K + "forced", formName(f)));
        int heldColour = s.warn;
        if (held.isEmpty() && view.shift().isPresent()) {
            held = Optional.of(Component.translatable(K + "shifted", shiftName(view.shift().get())));
            heldColour = s.accentLight(accent);
        } else if (held.isEmpty() && view.restSeconds() > 0) {
            held = Optional.of(Component.translatable(K + "resting", view.restSeconds()));
            heldColour = s.muted;
        }
        if (held.isPresent()) {
            Component c = held.get();
            int colour = heldColour, hh = CharacterStyle.wrappedHeight(font, c, inner);
            sheet.add((g, mx, my) -> s.wrapped(g, font, c, left, y + h - s.padY - hh + 1, inner, colour));
        }
    }

    /** True form or human form, a toggle pair; the key's hint while it is bound. */
    private void layShape(CharacterScreen screen, CharacterStyle s, Font font, int x, int y, int w, int h, int accent) {
        int left = x + s.padX, inner = w - 2 * s.padX;
        Component heading = Component.translatable(K + "shape");
        Component about = Component.translatable(K + "shape_about");
        int aboutH = CharacterStyle.wrappedHeight(font, about, inner);
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, heading, left, y + s.padY, s.heading);
            s.wrapped(g, font, about, left, y + s.padY + s.line + 3, inner, s.secondary);
        });
        int by = y + s.padY + s.line + 3 + aboutH + 6, bw = (inner - 4) / 2, bh = 20;
        screen.add(LacquerButton.toggle(s, accent, !view.human(), Component.translatable(K + "true_form"),
                b -> PacketDistributor.sendToServer(new FormPayloads.ToggleHuman()), left, by, bw, bh));
        screen.add(LacquerButton.toggle(s, accent, view.human(), Component.translatable(K + "human_form"),
                b -> PacketDistributor.sendToServer(new FormPayloads.ToggleHuman()), left + bw + 4, by, inner - bw - 4, bh));
        if (view.choosesKin()) {
            int ky = by + bh + 8, kw = (inner - 12) / 4;
            Component ask = Component.translatable(K + "choose_kin");
            sheet.add((g, mx, my) -> s.text(g, font, CharacterStyle.fit(font, ask, inner), left, ky, s.accentLight(accent)));
            for (int i = 0; i < FormRules.KIN.size(); i++) {
                String kin = FormRules.KIN.get(i);
                screen.add(LacquerButton.accent(s, accent, Component.translatable(K + "kin." + kin),
                        b -> PacketDistributor.sendToServer(new FormPayloads.Kin(kin)), left + i * (kw + 4), ky + s.line, kw, 18));
            }
            return;
        }
        if (!FormsClient.humanKey().isUnbound()) {
            Component hint = Component.translatable(K + "key_hint", FormsClient.humanKey().getTranslatedKeyMessage());
            int hh = CharacterStyle.wrappedHeight(font, hint, inner);
            sheet.add((g, mx, my) -> s.wrapped(g, font, hint, left, y + h - s.padY - hh + 1, inner, s.muted));
        }
    }

    /** The shifts on offer: one row each in a well, taken or left; one at a time. */
    private void layShifts(CharacterScreen screen, CharacterStyle s, Font font, int x, int y, int w, int h, int accent) {
        int left = x + s.padX, inner = w - 2 * s.padX, rowH = 24, bw = 110;
        Component heading = Component.translatable(K + "shifts");
        Component note = Component.translatable(K + "shifts_note");
        int noteH = CharacterStyle.wrappedHeight(font, note, inner);
        sheet.add((g, mx, my) -> {
            s.card(g, x, y, w, h);
            s.text(g, font, heading, left, y + s.padY, s.heading);
            s.wrapped(g, font, note, left, y + h - s.padY - noteH + 1, inner, s.muted);
        });
        int ry = y + s.padY + s.line + 3, bottom = y + h - s.padY - noteH - 2;
        if (view.shifts().isEmpty()) {
            Component none = Component.translatable(K + "no_shifts");
            int at = ry;
            sheet.add((g, mx, my) -> s.text(g, font, none, left, at + 2, s.muted));
            return;
        }
        for (String id : view.shifts()) {
            if (ry + rowH > bottom) break;
            boolean holding = view.shift().filter(id::equals).isPresent();
            Component name = shiftName(id);
            Component state = Component.translatable(K + (holding ? "shift_held" : "shift_cost"));
            int at = ry;
            sheet.add((g, mx, my) -> {
                s.well(g, left, at, inner, rowH);
                int ty = at + (rowH - 8) / 2;
                s.text(g, font, CharacterStyle.fit(font, name, inner - bw - 14), left + 7, ty, holding ? s.accentLight(accent) : s.text);
                int nameW = Math.min(font.width(name), inner - bw - 14);
                int room = inner - bw - 14 - nameW - 10;
                if (room > 20) s.textRight(g, font, CharacterStyle.fit(font, state, room), left + inner - bw - 6, ty, holding ? s.accentLight(accent) : s.muted);
            });
            LacquerButton b = LacquerButton.accent(s, accent, Component.translatable(K + (holding ? "shift_leave" : "shift_take"), name),
                    btn -> PacketDistributor.sendToServer(new FormPayloads.Shift(id)), left + inner - bw - 2, ry + 2, bw, rowH - 4);
            // one shift at a time (the server says why it refuses one: resting, short of magicules)
            b.active = holding || view.shift().isEmpty();
            screen.add(b);
            ry += rowH + 4;
        }
    }

    @Override
    public List<Component> tooltip(int mouseX, int mouseY) {
        return sheet.tooltip(mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics g, Font font, int x, int y, int w, int h, int mouseX, int mouseY) {
        sheet.draw(g, mouseX, mouseY);
    }

    /** {@code form.<ns>.<path>} if named, else the path in words. */
    private static Component formName(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return Component.literal(id);
        String words = rl.getPath().replace('_', ' ');
        words = words.isEmpty() ? words : Character.toUpperCase(words.charAt(0)) + words.substring(1);
        return Component.translatableWithFallback("form." + rl.getNamespace() + "." + rl.getPath(), words);
    }

    /** {@code shift.<ns>.<path>} if named, else the path in words. */
    private static Component shiftName(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return Component.literal(id);
        return Component.translatableWithFallback("shift." + rl.getNamespace() + "." + rl.getPath(), formName(id).getString());
    }

    private static Component effectName(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Component.literal(id)
                : BuiltInRegistries.MOB_EFFECT.getOptional(rl).map(e -> e.getDisplayName()).orElse(Component.literal(id));
    }
}
