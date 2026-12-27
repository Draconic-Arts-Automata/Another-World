package nz.co.draconicartsautomata.tensura_anotherworld.summons.client;

import java.util.ArrayList;
import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.core.Wish;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.network.CallPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.Service.Answer;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.Service.Stage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** What a caller wants of the player they summoned, and the answers to it. Closing it answers nothing: a right click on them opens it again. */
public final class CallScreen extends Screen {
    private static final String K = "screen.tensura_anotherworld.call.";
    private static final int WIDE = 300;
    private static final int EDGE = 12;
    private static final int TEXT = 0xFFE4DCEC;
    private static final int DIM = 0xFFA79FB5;
    private final CallPayloads.Ask ask;
    private final int accent;
    private final List<Component> body = new ArrayList<>();
    private final List<FormattedCharSequence> lines = new ArrayList<>();
    private int left;
    private int top;
    private int high;

    private CallScreen(CallPayloads.Ask ask) {
        super(Component.translatable(K + (ask.stage() == Stage.PAID.ordinal() ? "thanks" : "title"), ask.caller()));
        this.ask = ask;
        this.accent = 0xFF000000 | Affinity.byName(ask.kin()).map(Affinity::color).orElse(0xC8324B);
    }

    public static void open(CallPayloads.Ask ask) {
        Minecraft.getInstance().setScreen(new CallScreen(ask));
    }

    private Wish wish() {
        return Wish.values()[Math.floorMod(ask.wish(), Wish.values().length)];
    }

    private String wishKey() {
        return K + "wish." + (demon() && wish() == Wish.PROTECT ? "raid" : demon() ? wish().id() : wish().id() + "_labyrinth");
    }

    private boolean demon() {
        return Affinity.byName(ask.kin()).isEmpty();
    }

    @Override
    protected void init() {
        body.clear();
        lines.clear();
        List<Button> buttons = new ArrayList<>();
        if (ask.stage() == Stage.PAID.ordinal()) {
            body.add(Component.translatable(K + (demon() ? "paid.demon" : "paid.spirit")));
            buttons.add(answer("home", Answer.GO_HOME));
            buttons.add(answer(demon() ? "body" : "stay", Answer.STAY));
        } else if (ask.stage() == Stage.WORKING.ordinal() || ask.stage() == Stage.FOLLOWING.ordinal()) {
            body.add(Component.translatable(wishKey()));
            body.add(Component.translatable(K + "terms_left", (ask.seconds() + 59) / 60, ask.payment()));
            buttons.add(Button.builder(Component.translatable(K + "go_on"), b -> onClose()).bounds(0, 0, WIDE - EDGE * 2, 20).build());
            buttons.add(answer("give_up", Answer.REFUSE));
        } else {
            body.add(Component.translatable(wishKey()));
            body.add(Component.translatable(K + "terms", ask.seconds() / 60, ask.payment()));
            body.add(Component.translatable(K + (!demon() ? "choice" : ask.held() ? "held" : "free")));
            buttons.add(answer(demon() ? "agree" : "follow", Answer.AGREE));
            if (!ask.held()) {
                buttons.add(answer("break_free", Answer.BREAK_FREE));
            }
            buttons.add(answer(demon() ? "refuse" : "stay_behind", Answer.REFUSE));
        }
        for (Component c : body) {
            lines.addAll(font.split(c, WIDE - EDGE * 2));
            lines.add(FormattedCharSequence.EMPTY);
        }
        high = 30 + lines.size() * 10 + buttons.size() * 23 + 8;
        left = (width - WIDE) / 2;
        top = Math.max(4, (height - high) / 2);
        int y = top + high - buttons.size() * 23 - 6;
        for (Button b : buttons) {
            b.setPosition(left + EDGE, y);
            addRenderableWidget(b);
            y += 23;
        }
    }

    private Button answer(String key, Answer answer) {
        return Button.builder(Component.translatable(K + key), b -> {
            PacketDistributor.sendToServer(new CallPayloads.Say(answer.ordinal()));
            onClose();
        }).bounds(0, 0, WIDE - EDGE * 2, 20).build();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // The world stays in sight: things go on around you
        g.fill(left - 1, top - 1, left + WIDE + 1, top + high + 1, accent);
        g.fill(left, top, left + WIDE, top + high, 0xF0181422);
        g.fill(left + EDGE, top + 21, left + WIDE - EDGE, top + 22, accent);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawCenteredString(font, title, left + WIDE / 2, top + 8, TEXT);
        int y = top + 30;
        int first = font.split(body.getFirst(), WIDE - EDGE * 2).size();
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), left + EDGE, y, i < first ? TEXT : DIM);
            y += 10;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
