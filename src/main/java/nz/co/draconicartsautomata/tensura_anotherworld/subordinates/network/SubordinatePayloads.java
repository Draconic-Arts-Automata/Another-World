package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network;

import io.netty.buffer.ByteBuf;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.client.SubordinatesClientHooks;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Command;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Orders;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.SubordinateActions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * Server -> client: a subordinate's screen, the Subordinates tab. Client -> server: a Skills-tab button
 * ({@link SubordinateActions}), a Subordinates-tab button ({@code refresh}, {@code open}, {@code tell}, {@code broadcast},
 * {@code command}).
 */
public final class SubordinatePayloads {
    private SubordinatePayloads() {
    }

    public record Show(SubordinateView view) implements CustomPacketPayload {
        public static final Type<Show> TYPE = new Type<>(Subordinates.id("subordinates/show"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Show> STREAM_CODEC =
                ByteBufCodecs.fromCodecWithRegistries(SubordinateView.CODEC).map(Show::new, Show::view);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Listing(RosterView view) implements CustomPacketPayload {
        public static final Type<Listing> TYPE = new Type<>(Subordinates.id("subordinates/list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Listing> STREAM_CODEC =
                ByteBufCodecs.fromCodecWithRegistries(RosterView.CODEC).map(Listing::new, Listing::view);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A Skills-tab button: on subordinate {@code sub}, {@code action} with {@code arg}, the preset shown being {@code preset}. */
    public record Act(String sub, String action, String arg, int preset) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(Subordinates.id("subordinates/act"));
        public static final StreamCodec<ByteBuf, Act> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Act::sub, ByteBufCodecs.STRING_UTF8, Act::action, ByteBufCodecs.STRING_UTF8, Act::arg,
                ByteBufCodecs.VAR_INT, Act::preset, Act::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A Subordinates-tab button: {@code action} for subordinate {@code sub} ("" for all), with the master's preset (or the command's number) {@code preset}. */
    public record Order(String action, String sub, int preset) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(Subordinates.id("subordinates/order"));
        public static final StreamCodec<ByteBuf, Order> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Order::action, ByteBufCodecs.STRING_UTF8, Order::sub, ByteBufCodecs.VAR_INT, Order::preset, Order::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToClient(Show.TYPE, Show.STREAM_CODEC, (p, ctx) -> SubordinatesClientHooks.show(p.view()));
        r.playToClient(Listing.TYPE, Listing.STREAM_CODEC, (p, ctx) -> SubordinatesClientHooks.list(p.view()));
        r.playToServer(Act.TYPE, Act.STREAM_CODEC, SubordinatePayloads::onAct);
        r.playToServer(Order.TYPE, Order.STREAM_CODEC, SubordinatePayloads::onOrder);
    }

    /** Opens (or refreshes) a subordinate's screen for its master. */
    public static void open(ServerPlayer player, LivingEntity sub) {
        PacketDistributor.sendToPlayer(player, new Show(SubordinateView.of(player, sub)));
    }

    private static @Nullable LivingEntity subordinate(ServerPlayer player, String id) {
        try {
            return Orders.find(player.server, UUID.fromString(id));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static void onAct(Act p, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        LivingEntity sub = subordinate(player, p.sub());
        if (sub == null || !SubordinateActions.mine(player, sub)) return;
        PacketDistributor.sendToPlayer(player, new Show(act(player, sub, p)));
    }

    /** Runs a Skills-tab action; the view afterwards, with its outcome. */
    public static SubordinateView act(ServerPlayer player, LivingEntity sub, Act p) {
        SubordinateActions.Result result = SubordinateActions.act(player, sub, p.action(), p.arg(), p.preset());
        return SubordinateView.of(player, sub).withMessage(Optional.ofNullable(result).map(SubordinateView.Message::of));
    }

    private static void onOrder(Order p, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        if (p.action().equals("open")) {
            LivingEntity sub = subordinate(player, p.sub());
            if (sub != null && SubordinateActions.mine(player, sub)) open(player, sub);
            return;
        }
        PacketDistributor.sendToPlayer(player, new Listing(order(player, p)));
    }

    /** A {@link Command} (by number) for one subordinate, or for all ("" as its id). */
    private static @Nullable SubordinateActions.Result command(ServerPlayer player, String sub, int number) {
        if (number < 0 || number >= Command.values().length) return null;
        try {
            return Orders.command(player, sub.isEmpty() ? null : UUID.fromString(sub), Command.values()[number]);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Runs a Subordinates-tab order ({@code refresh}, {@code tell}, {@code broadcast}, {@code command}); the tab's view afterwards. */
    public static RosterView order(ServerPlayer player, Order p) {
        SubordinateActions.Result result = switch (p.action()) {
            case "tell" -> {
                UUID id;
                try {
                    id = UUID.fromString(p.sub());
                } catch (IllegalArgumentException e) {
                    yield null;
                }
                yield Orders.tell(player, id, p.preset());
            }
            case "broadcast" -> Orders.broadcast(player, p.preset());
            case "command" -> command(player, p.sub(), p.preset());
            default -> null;
        };
        return RosterView.of(player).withMessage(Optional.ofNullable(result).map(SubordinateView.Message::of));
    }
}
