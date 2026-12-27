package nz.co.draconicartsautomata.tensura_anotherworld.summons.network;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.Calls;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.Service;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** What a caller says to a called player, and the answer. */
public final class CallPayloads {
    /** Opens the screen; set on the client only. */
    public static Consumer<Ask> open = ask -> { };

    private CallPayloads() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
            .playToClient(Ask.TYPE, Ask.STREAM_CODEC, (ask, ctx) -> open.accept(ask))
            .playToServer(Say.TYPE, Say.STREAM_CODEC, (say, ctx) -> {
                Service.Answer[] all = Service.Answer.values();
                if (ctx.player() instanceof ServerPlayer player && say.answer() >= 0 && say.answer() < all.length) {
                    Calls.answer(player, all[say.answer()]);
                }
            });
    }

    /** @param stage {@link Service.Stage}, asked or paid
     *  @param seconds how long the wish may take
     *  @param payment EP added when it is fulfilled
     *  @param waits seconds the caller waits for an answer */
    public record Ask(String kin, String caller, int wish, int stage, boolean held, int seconds, int payment, int waits) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Races.id("summons/ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> STREAM_CODEC = StreamCodec.of(
            (buf, a) -> {
                buf.writeUtf(a.kin);
                buf.writeUtf(a.caller);
                buf.writeVarInt(a.wish);
                buf.writeVarInt(a.stage);
                buf.writeBoolean(a.held);
                buf.writeVarInt(a.seconds);
                buf.writeVarInt(a.payment);
                buf.writeVarInt(a.waits);
            },
            buf -> new Ask(buf.readUtf(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt()));

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    public record Say(int answer) implements CustomPacketPayload {
        public static final Type<Say> TYPE = new Type<>(Races.id("summons/say"));
        public static final StreamCodec<ByteBuf, Say> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Say::answer, Say::new);

        @Override
        public Type<Say> type() {
            return TYPE;
        }
    }
}
