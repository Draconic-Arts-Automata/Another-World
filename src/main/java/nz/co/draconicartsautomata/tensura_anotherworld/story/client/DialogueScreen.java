package nz.co.draconicartsautomata.tensura_anotherworld.story.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import nz.co.draconicartsautomata.esicore.client.CharacterStyle;
import nz.co.draconicartsautomata.esicore.client.LacquerButton;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import nz.co.draconicartsautomata.tensura_anotherworld.story.entity.StoryPerson;
import nz.co.draconicartsautomata.tensura_anotherworld.story.network.StoryPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/** Two people talking: who speaks stands large on the left, their words run out below, and the player's replies are buttons. */
public class DialogueScreen extends Screen {
    private static final float SPEED = 1.6F;
    private static final int LINE = 11;
    private static final int REPLY = 18;
    private static final int ROWS = 4;
    /** In blocks, with horns and hats; whoever isn't here is of ordinary height. */
    private static final Map<String, Float> TALL = Map.of("wick", 1.45F, "wick_lost", 1.45F, "dunmara", 1.65F, "oszra", 2.65F, "tamsin", 2.1F, "sedge", 2.4F, "avarel", 2.6F, "avarel_named", 2.6F);

    /** How somebody sounds, and the colour of their name. */
    private record Manner(SoundEvent sound, float pitch, int colour) {
    }

    private static final Manner NOBODY = new Manner(SoundEvents.AMETHYST_BLOCK_CHIME, 0.5F, 0xC9CFDA);
    private static final Map<String, Manner> MANNERS = Map.of(
            "wick", new Manner(SoundEvents.NOTE_BLOCK_BELL.value(), 1.5F, 0xE8B65A),
            "wick_lost", new Manner(SoundEvents.NOTE_BLOCK_HAT.value(), 0.9F, 0x9A9A9A),
            "dunmara", new Manner(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8F, 0xE07A4A),
            "oszra", new Manner(SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 0.7F, 0xD0586A),
            "tamsin", new Manner(SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), 1.1F, 0x6FB3D9),
            "sedge", new Manner(SoundEvents.NOTE_BLOCK_FLUTE.value(), 0.6F, 0x8FBF6A),
            "avarel", new Manner(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 0xF2D98A),
            "avarel_named", new Manner(SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 0xF2D98A));

    private final StoryPayloads.Scene scene;
    @Nullable
    private final Screen back;
    private final Deque<Iterator<JsonElement>> rest = new ArrayDeque<>();
    private final List<Integer> picks = new ArrayList<>();
    private final Map<String, LivingEntity> cast = new java.util.HashMap<>();

    private String who = "";
    /** Who is drawn: the last person who said something. */
    private String shown = "";
    private Component words = Component.empty();
    private List<FormattedCharSequence> rows = List.of();
    @Nullable
    private JsonArray replies;
    private int length;
    private float out;
    private int age;
    private float enter;
    private boolean done;

    private int px;
    private int py;
    private int pw;
    private int ph;

    public DialogueScreen(StoryPayloads.Scene scene, @Nullable Screen back) {
        super(Component.translatable("screen.tensura_anotherworld.story.tab"));
        this.scene = scene;
        this.back = back;
        rest.push(JsonParser.parseString(scene.json()).getAsJsonArray().iterator());
        next();
    }

    public StoryPayloads.Scene scene() {
        return scene;
    }

    /** Fills words, or replies when it is the player's turn; closes at the end. */
    private void next() {
        while (!rest.isEmpty() && !rest.peek().hasNext()) {
            rest.pop();
        }
        if (rest.isEmpty()) {
            finish();
            return;
        }
        JsonObject o = rest.peek().next().getAsJsonObject();
        if (o.has("replies")) {
            replies = o.getAsJsonArray("replies");
            return;
        }
        who = o.has("who") ? o.get("who").getAsString() : "";
        if (!who.isEmpty()) {
            if (!who.equals(shown)) {
                enter = 0.0F;
            }
            shown = who;
        }
        words = words(o.get("text").getAsString(), who.isEmpty());
        length = words.getString().length();
        out = 0.0F;
        wrap();
    }

    /** *Starred* words lean; in narration everything leans, and starred words stand straight. */
    private static Component words(String text, boolean narration) {
        MutableComponent c = Component.empty();
        String[] parts = text.split("\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            c.append(Component.literal(parts[i]).withStyle(Style.EMPTY.withItalic(i % 2 == 1 != narration)));
        }
        return c;
    }

    private void wrap() {
        if (font != null && pw > 0) {
            rows = font.split(words, pw - 28);
        }
    }

    @Override
    protected void init() {
        pw = Math.min(400, width - 24);
        ph = 24 + ROWS * LINE + 14;
        px = (width - pw) / 2;
        py = height - ph - 12;
        wrap();
        buttons();
    }

    private boolean spoken() {
        return out >= length;
    }

    private void buttons() {
        clearWidgets();
        if (replies == null) {
            return;
        }
        CharacterStyle s = CharacterStyle.get();
        int w = 120;
        for (JsonElement r : replies) {
            w = Math.max(w, font.width(label(r)) + 20);
        }
        w = Math.min(w, pw);
        int n = replies.size();
        for (int i = 0; i < n; i++) {
            int pick = i;
            addRenderableWidget(LacquerButton.accent(s, manner(shown).colour, CharacterStyle.fit(font, label(replies.get(i)), w - 12), b -> reply(pick), px + pw - w,
                    py - 8 - (n - i) * (REPLY + 3), w, REPLY));
        }
    }

    private static Component label(JsonElement reply) {
        return words(reply.getAsJsonObject().get("text").getAsString(), false);
    }

    private void reply(int pick) {
        if (replies == null || pick >= replies.size()) {
            return;
        }
        JsonArray lines = replies.get(pick).getAsJsonObject().getAsJsonArray("lines");
        picks.add(pick);
        replies = null;
        rest.push(lines.iterator());
        next();
        buttons();
    }

    private void press() {
        if (done || replies != null) {
            return;
        }
        if (!spoken()) {
            out = length;
        } else {
            next();
            if (!done) {
                buttons();
            }
        }
    }

    private void finish() {
        if (!done) {
            done = true;
            if (!scene.again()) {
                PacketDistributor.sendToServer(new StoryPayloads.Told(scene.id(), List.copyOf(picks)));
            }
            StoryClient.left(scene, true);
            Minecraft.getInstance().setScreen(back);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(back);
    }

    /** Also when another screen pushes this one away: the scene comes back later. */
    @Override
    public void removed() {
        if (!done) {
            done = true;
            StoryClient.left(scene, false);
            if (!scene.again()) {
                PacketDistributor.sendToServer(new StoryPayloads.Ask("left"));
            }
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) {
            return true;
        }
        press();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_4 && replies != null) {
            reply(key - GLFW.GLFW_KEY_1);
            return true;
        }
        if (replies == null && (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_E)) {
            press();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private static Manner manner(String who) {
        return MANNERS.getOrDefault(who, NOBODY);
    }

    @Override
    public void tick() {
        age++;
        enter = Math.min(1.0F, enter + 0.2F);
        cast.values().forEach(e -> e.tickCount++);
        if (!spoken()) {
            out = Math.min(length, out + SPEED);
            if (!who.isEmpty() && age % 3 == 0) {
                Manner m = manner(who);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(m.sound, m.pitch + (age * 7 % 5) * 0.04F, 0.12F));
            }
        }
    }

    @Nullable
    private LivingEntity actor(String who) {
        String body = who.equals("wick_lost") ? "wick" : who.equals("avarel_named") ? "avarel" : who;
        if (body.isEmpty() || body.equals("voice") || minecraft.level == null) {
            return null;
        }
        return cast.computeIfAbsent(body, b -> {
            LivingEntity e;
            if (b.equals("avarel")) {
                e = Story.AVAREL.get().create(minecraft.level);
            } else {
                StoryPerson p = Story.PERSON.get().create(minecraft.level);
                p.be(b, null);
                e = p;
            }
            // out of sight, so that no name hangs over the picture
            e.setPos(minecraft.player.getX(), minecraft.player.getY() + 4000.0, minecraft.player.getZ());
            e.yBodyRot = e.yBodyRotO = e.yHeadRot = e.yHeadRotO = 180.0F;
            e.setYRot(180.0F);
            return e;
        });
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (shown.equals("voice") || shown.isEmpty() && scene.id().equals("voice")) {
            g.fill(0, 0, width, height, 0xFF050507);
            float breath = 0.5F + 0.5F * Mth.sin((age + partialTick) * 0.05F);
            int glow = (int) (10 + 14 * breath) << 24 | 0xC9CFDA;
            for (int r = 5; r > 0; r--) {
                g.fillGradient(width / 2 - r * 24, height / 3 - r * 10, width / 2 + r * 24, height / 3, 0, glow);
                g.fillGradient(width / 2 - r * 24, height / 3, width / 2 + r * 24, height / 3 + r * 10, glow, 0);
            }
        } else {
            g.fillGradient(0, 0, width, height, 0x30000000, 0xB0000000);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (done) {
            return;
        }
        renderBackground(g, mouseX, mouseY, partialTick);
        CharacterStyle s = CharacterStyle.get();
        Manner m = manner(shown);
        LivingEntity actor = actor(shown);
        if (actor != null) {
            float in = Mth.clamp(enter + partialTick * 0.2F, 0.0F, 1.0F);
            float tall = TALL.getOrDefault(shown, 2.0F);
            float size = Math.min((py - 8) / (tall * 0.74F), height * 0.46F);
            float feet = py + tall * 0.26F * size;
            float x = px + 66 - (1.0F - in) * 14.0F;
            Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).rotateY(0.42F);
            g.enableScissor(0, 0, width, py + 2);
            InventoryScreen.renderEntityInInventory(g, x, feet, size, new Vector3f(0.0F, 0.0F, 0.0F), pose, null, actor);
            g.disableScissor();
        }
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 400.0F);
        s.box(g, px, py, pw, ph, 0xF0000000 | s.lacquer & 0xFFFFFF, s.frameEdge);
        s.frame(g, px, py, pw, ph, 3);
        int top = py + 12;
        if (!who.isEmpty()) {
            Component name = Story.name(who);
            int w = font.width(name) + 16;
            s.box(g, px + 10, py - 8, w, 16, 0xFF000000 | s.lacquer & 0xFFFFFF, 0xFF000000 | m.colour);
            s.text(g, font, name, px + 18, py - 4, 0xFF000000 | m.colour);
            top += 4;
        }
        int[] left = {(int) out};
        int colour = who.isEmpty() ? s.secondary : s.text;
        for (int i = 0; i < rows.size() && left[0] > 0; i++) {
            FormattedCharSequence row = rows.get(i);
            g.drawString(font, (FormattedCharSequence) sink -> row.accept((at, style, c) -> left[0]-- > 0 && sink.accept(at, style, c)), px + 14, top + i * LINE, colour, false);
        }
        Component foot = Component.translatable("screen.tensura_anotherworld.story." + (replies != null ? "choose" : "go_on"));
        if (replies != null || spoken()) {
            float fade = 0.8F + 0.2F * Mth.sin((age + partialTick) * 0.15F);
            s.textRight(g, font, foot, px + pw - 12, py + ph - 14, CharacterStyle.mix(s.lacquer, s.muted, fade));
        }
        for (var w : renderables) {
            w.render(g, mouseX, mouseY, partialTick);
        }
        g.pose().popPose();
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
