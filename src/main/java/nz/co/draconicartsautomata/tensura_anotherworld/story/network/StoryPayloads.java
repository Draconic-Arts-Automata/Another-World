package nz.co.draconicartsautomata.tensura_anotherworld.story.network;

import io.netty.buffer.ByteBuf;
import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.story.client.StoryClient;
import nz.co.draconicartsautomata.tensura_anotherworld.story.world.Teller;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class StoryPayloads {
    private StoryPayloads() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(Scene.TYPE, Scene.CODEC, (p, ctx) -> StoryClient.play(p));
        registrar.playToClient(Page.TYPE, Page.CODEC, (p, ctx) -> StoryClient.page(p));
        registrar.playToServer(Told.TYPE, Told.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                Teller.told(player, p.scene(), p.picks());
            }
        });
        registrar.playToServer(Ask.TYPE, Ask.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                Teller.ask(player, p.what());
            }
        });
    }

    /** A scene to play. again: only reading it once more, so nothing comes of it. */
    public record Scene(String id, String json, boolean again) implements CustomPacketPayload {
        public static final Type<Scene> TYPE = new Type<>(Races.id("story/scene"));
        static final StreamCodec<ByteBuf, Scene> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Scene::id, ByteBufCodecs.stringUtf8(1 << 17),
                Scene::json, ByteBufCodecs.BOOL, Scene::again, Scene::new);

        @Override
        public Type<Scene> type() {
            return TYPE;
        }
    }

    /** The player heard a scene to its end; picks are the replies they gave, in order. */
    public record Told(String scene, List<Integer> picks) implements CustomPacketPayload {
        public static final Type<Told> TYPE = new Type<>(Races.id("story/told"));
        static final StreamCodec<ByteBuf, Told> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Told::scene,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(32)), Told::picks, Told::new);

        @Override
        public Type<Told> type() {
            return TYPE;
        }
    }

    /** From the Story page: "page", "call", or "again" and a scene; "left" when a scene is walked out of. */
    public record Ask(String what) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Races.id("story/ask"));
        static final StreamCodec<ByteBuf, Ask> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Ask::what, Ask::new);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    public record Line(String text, boolean met) {
        static final StreamCodec<ByteBuf, Line> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Line::text, ByteBufCodecs.BOOL, Line::met, Line::new);
    }

    public record Past(String id, String title, String recap) {
        static final StreamCodec<ByteBuf, Past> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Past::id, ByteBufCodecs.STRING_UTF8, Past::title,
                ByteBufCodecs.STRING_UTF8, Past::recap, Past::new);
    }

    /** What the Story page shows. caller: who would come if asked, or empty. */
    public record Page(String chapter, String title, String journal, List<Line> goals, String caller, List<Past> past) implements CustomPacketPayload {
        public static final Type<Page> TYPE = new Type<>(Races.id("story/page"));
        static final StreamCodec<RegistryFriendlyByteBuf, Page> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Page::chapter,
                ByteBufCodecs.STRING_UTF8, Page::title, ByteBufCodecs.STRING_UTF8, Page::journal, Line.CODEC.apply(ByteBufCodecs.list()), Page::goals,
                ByteBufCodecs.STRING_UTF8, Page::caller, Past.CODEC.apply(ByteBufCodecs.list()), Page::past, Page::new);

        @Override
        public Type<Page> type() {
            return TYPE;
        }
    }
}
