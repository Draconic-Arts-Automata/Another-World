package nz.co.draconicartsautomata.tensura_anotherworld.skills.network;

import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.client.PathTab;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.UltimatePath;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Paths;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;

/** Client -> server: the Paths page was opened. Server -> client: the ultimates held and the paths to the others. */
public final class PathPayloads {
    private PathPayloads() {
    }

    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Skills.id("skills/paths_request"));
        public static final StreamCodec<ByteBuf, Request> STREAM_CODEC = StreamCodec.unit(new Request());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record View(int held, List<UltimatePath> paths) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(Skills.id("skills/paths"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, View::held,
                ByteBufCodecs.fromCodecWithRegistries(UltimatePath.CODEC).apply(ByteBufCodecs.list()), View::paths, View::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        MapPayloads.register(registrar);
        registrar.playToClient(View.TYPE, View.STREAM_CODEC, (payload, ctx) -> PathTab.receive(payload));
        registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, new View(Paths.held(player), Paths.of(player)));
        });
    }
}
