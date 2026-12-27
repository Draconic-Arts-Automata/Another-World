package nz.co.draconicartsautomata.tensura_anotherworld.skills.network;

import io.netty.buffer.ByteBuf;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.WorldMap;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.client.MapScreen;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.ChunkSet;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** World Map: the server opens it, the client asks for the regions it shows and for the way to a place. */
public final class MapPayloads {
    private MapPayloads() {
    }

    /** Server to client: open the map; a way costs {@code cost} magicules. */
    public record Open(double cost) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(Skills.id("skills/map_open"));
        public static final StreamCodec<ByteBuf, Open> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.DOUBLE, Open::cost, Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: this region, please. */
    public record Ask(int x, int z) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Skills.id("skills/map_ask"));
        public static final StreamCodec<ByteBuf, Ask> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Ask::x, ByteBufCodecs.VAR_INT, Ask::z, Ask::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to client: a region's colours (none: nothing explored there) and which of its chunks the player has been to. */
    public record Region(int x, int z, byte[] colours, long[] been) implements CustomPacketPayload {
        public static final Type<Region> TYPE = new Type<>(Skills.id("skills/map_region"));
        private static final StreamCodec<ByteBuf, long[]> BITS = StreamCodec.of((buf, bits) -> {
            for (int i = 0; i < ChunkSet.WORDS; i++) buf.writeLong(bits[i]);
        }, buf -> {
            long[] bits = new long[ChunkSet.WORDS];
            for (int i = 0; i < bits.length; i++) bits[i] = buf.readLong();
            return bits;
        });
        public static final StreamCodec<ByteBuf, Region> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Region::x, ByteBufCodecs.VAR_INT, Region::z,
                ByteBufCodecs.byteArray(WorldMap.PIXELS * WorldMap.PIXELS), Region::colours, BITS, Region::been, Region::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: take me to this place. */
    public record Go(int x, int z) implements CustomPacketPayload {
        public static final Type<Go> TYPE = new Type<>(Skills.id("skills/map_go"));
        public static final StreamCodec<ByteBuf, Go> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Go::x, ByteBufCodecs.VAR_INT, Go::z, Go::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Open.TYPE, Open.STREAM_CODEC, (payload, ctx) -> MapScreen.open(payload.cost()));
        registrar.playToClient(Region.TYPE, Region.STREAM_CODEC, (payload, ctx) -> MapScreen.receive(payload));
        registrar.playToServer(Ask.TYPE, Ask.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) WorldMap.send(player, payload.x(), payload.z());
        });
        registrar.playToServer(Go.TYPE, Go.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) WorldMap.go(player, payload.x(), payload.z());
        });
    }
}
