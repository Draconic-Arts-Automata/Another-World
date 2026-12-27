package nz.co.draconicartsautomata.tensura_anotherworld.forms.network;

import io.netty.buffer.ByteBuf;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.client.FormTab;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.FormTicker;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.Shifts;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server -> client: which form an entity shows, and the Form tab's view. Client -> server: toggle my human form, take
 * or leave a shift, ask for the view.
 */
public final class FormPayloads {
    /** Client side: entity id -> form id shown (absent = normal body). */
    public static final Map<Integer, String> SHOWN = new ConcurrentHashMap<>();

    private FormPayloads() {
    }

    public record Sync(int entity, String form) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Forms.id("forms/sync"));
        public static final StreamCodec<ByteBuf, Sync> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sync::entity, ByteBufCodecs.STRING_UTF8, Sync::form, Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ToggleHuman() implements CustomPacketPayload {
        public static final Type<ToggleHuman> TYPE = new Type<>(Forms.id("forms/toggle_human"));
        public static final StreamCodec<ByteBuf, ToggleHuman> STREAM_CODEC = StreamCodec.unit(new ToggleHuman());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client -> server: take shift {@code id}, or leave it if I hold it. */
    public record Shift(String id) implements CustomPacketPayload {
        public static final Type<Shift> TYPE = new Type<>(Forms.id("forms/shift"));
        public static final StreamCodec<ByteBuf, Shift> STREAM_CODEC = ByteBufCodecs.STRING_UTF8.map(Shift::new, Shift::id);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client -> server: I am of this animal kind (a beastfolk's one choice). */
    public record Kin(String kin) implements CustomPacketPayload {
        public static final Type<Kin> TYPE = new Type<>(Forms.id("forms/kin"));
        public static final StreamCodec<ByteBuf, Kin> STREAM_CODEC = ByteBufCodecs.STRING_UTF8.map(Kin::new, Kin::kin);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server -> client: the Form tab's view. */
    public record Status(FormView view) implements CustomPacketPayload {
        public static final Type<Status> TYPE = new Type<>(Forms.id("forms/status"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Status> STREAM_CODEC =
                ByteBufCodecs.fromCodecWithRegistries(FormView.CODEC).map(Status::new, Status::view);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client -> server: send me my Form tab's view. */
    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Forms.id("forms/request"));
        public static final StreamCodec<ByteBuf, Request> STREAM_CODEC = StreamCodec.unit(new Request());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Sync.TYPE, Sync.STREAM_CODEC, (payload, ctx) -> {
            if (payload.form().isEmpty()) SHOWN.remove(payload.entity());
            else SHOWN.put(payload.entity(), payload.form());
        });
        registrar.playToServer(ToggleHuman.TYPE, ToggleHuman.STREAM_CODEC, FormPayloads::toggle);
        registrar.playToServer(Shift.TYPE, Shift.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                Shifts.toggle(player, payload.id());
                sendStatus(player);
            }
        });
        registrar.playToServer(Kin.TYPE, Kin.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                FormTicker.chooseKin(player, payload.kin());
                sendStatus(player);
            }
        });
        registrar.playToClient(Status.TYPE, Status.STREAM_CODEC, (payload, ctx) -> FormTab.receive(payload.view()));
        registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) sendStatus(player);
        });
    }

    private static void toggle(ToggleHuman payload, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer player) {
            FormTicker.toggleHuman(player);
            sendStatus(player);
        }
    }

    public static void sendStatus(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new Status(FormView.of(player)));
    }
}
