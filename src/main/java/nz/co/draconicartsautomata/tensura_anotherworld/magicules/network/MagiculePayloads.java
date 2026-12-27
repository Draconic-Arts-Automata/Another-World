package nz.co.draconicartsautomata.tensura_anotherworld.magicules.network;

import io.netty.buffer.ByteBuf;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.client.MagiculeTab;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Client -> server: what are the magicules where I stand? Server -> client: the Magicules tab's view. */
public final class MagiculePayloads {
    private MagiculePayloads() {
    }

    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Magicules.id("magicules/request"));
        public static final StreamCodec<ByteBuf, Request> STREAM_CODEC = StreamCodec.unit(new Request());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record View(MagiculeView view) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(Magicules.id("magicules/view"));
        public static final StreamCodec<ByteBuf, View> STREAM_CODEC = ByteBufCodecs.fromCodec(MagiculeView.CODEC).map(View::new, View::view);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player, new View(MagiculeView.of(player.serverLevel(), player.blockPosition())));
            }
        });
        registrar.playToClient(View.TYPE, View.STREAM_CODEC, (payload, ctx) -> MagiculeTab.receive(payload.view()));
    }
}
