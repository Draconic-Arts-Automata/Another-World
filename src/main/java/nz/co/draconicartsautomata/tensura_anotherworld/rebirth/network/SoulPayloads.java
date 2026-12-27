package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.network;

import io.netty.buffer.ByteBuf;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.Rebirth;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.client.SoulTab;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.world.SoulActions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

/** Client -> server: a Soul-tab button ({@code refresh}, {@code lock|unlock <skill>}, {@code ascend}). Server -> client: the tab's view. */
public final class SoulPayloads {
    private SoulPayloads() {
    }

    public record View(SoulView view) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Rebirth.MOD_ID, "rebirth/view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC =
                ByteBufCodecs.fromCodecWithRegistries(SoulView.CODEC).map(View::new, View::view);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Action(String action, String skill) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Rebirth.MOD_ID, "rebirth/action"));
        public static final StreamCodec<ByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Action::action, ByteBufCodecs.STRING_UTF8, Action::skill, Action::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(View.TYPE, View.STREAM_CODEC, (payload, ctx) -> SoulTab.receive(payload.view()));
        registrar.playToServer(Action.TYPE, Action.STREAM_CODEC, SoulPayloads::onAction);
    }

    private static void onAction(Action payload, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        SoulActions.Result result = apply(player, payload);
        PacketDistributor.sendToPlayer(player, new View(SoulView.of(player).withMessage(Optional.ofNullable(result).map(SoulView.Message::of))));
    }

    /** Runs one tab action; null for a plain refresh. */
    public static SoulActions.Result apply(ServerPlayer player, Action a) {
        return switch (a.action()) {
            case "lock" -> SoulActions.lock(player, a.skill());
            case "unlock" -> SoulActions.unlock(player, a.skill());
            case "ascend" -> SoulActions.ascend(player);
            default -> null;
        };
    }
}
