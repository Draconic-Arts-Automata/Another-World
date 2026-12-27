package nz.co.draconicartsautomata.tensura_anotherworld.story.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import nz.co.draconicartsautomata.esicore.client.CharacterTabs;
import nz.co.draconicartsautomata.tensura_anotherworld.races.client.CreatureRenderer;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import nz.co.draconicartsautomata.tensura_anotherworld.story.network.StoryPayloads;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class StoryClient {
    private static final List<String> PEOPLE = List.of("story/wick", "story/dunmara", "story/oszra", "story/tamsin", "story/sedge");
    /** Ticks before a scene that was walked out of may open by itself again. */
    private static final int LATER = 200;

    private static final Deque<StoryPayloads.Scene> WAITING = new ArrayDeque<>();
    private static String left = "";
    private static int leftFor;

    public StoryClient(IEventBus modBus) {
        CharacterTabs.register("tensura_anotherworld:story", 5, StoryTab::new);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(Story.PERSON.get(), ctx -> new CreatureRenderer<>(ctx, PEOPLE, p -> "story/" + p.who(), false, 1.0F, 0.4F, false, m -> {
            }));
            e.registerEntityRenderer(Story.HOLLOW.get(), ctx -> new CreatureRenderer<>(ctx, List.of("story/hollow"), h -> "story/hollow", false, 1.0F, 0.0F, false, m -> {
            }));
            e.registerEntityRenderer(Story.AVAREL.get(), ctx -> new CreatureRenderer<>(ctx, List.of("story/avarel", "story/avarel_kneels"),
                    a -> a.kneels() ? "story/avarel_kneels" : "story/avarel", false, 1.0F, 0.5F, false, m -> {
            }));
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            WAITING.clear();
            left = "";
            StoryTab.receive(null);
        });
    }

    /** A scene has come from the server. It waits until no other screen is open. */
    public static void play(StoryPayloads.Scene scene) {
        Minecraft mc = Minecraft.getInstance();
        boolean open = mc.screen instanceof DialogueScreen d && d.scene().id().equals(scene.id());
        if (open || WAITING.stream().anyMatch(s -> s.id().equals(scene.id())) || leftFor > 0 && scene.id().equals(left)) {
            return;
        }
        if (scene.again()) {
            mc.setScreen(new DialogueScreen(scene, mc.screen));
        } else {
            WAITING.add(scene);
        }
    }

    public static void page(StoryPayloads.Page page) {
        StoryTab.receive(page);
    }

    static void left(StoryPayloads.Scene scene, boolean byTalking) {
        left = scene.id();
        leftFor = byTalking ? 0 : LATER;
    }

    private static void tick(Minecraft mc) {
        if (leftFor > 0) {
            leftFor--;
        }
        if (!WAITING.isEmpty() && mc.screen == null && mc.getOverlay() == null && mc.player != null && mc.player.isAlive()) {
            mc.setScreen(new DialogueScreen(WAITING.poll(), null));
        }
    }
}
