package nz.co.draconicartsautomata.tensura_anotherworld.races.network;

import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server -> client: a creature's regional look and rank (drawn on the client). */
public final class RacesPayloads {
    /** Client side: entity id -> regional look (a Variants.Region ordinal), and rank (a Variants.Rank ordinal; common ones aren't kept). */
    public static final Map<Integer, Integer> SHOWN = new ConcurrentHashMap<>(), RANKS = new ConcurrentHashMap<>();

    private RacesPayloads() {
    }

    public record VariantShown(int entity, int region, int rank) implements CustomPacketPayload {
        public static final Type<VariantShown> TYPE = new Type<>(Races.id("races/variant"));
        public static final StreamCodec<ByteBuf, VariantShown> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, VariantShown::entity, ByteBufCodecs.VAR_INT, VariantShown::region, ByteBufCodecs.VAR_INT, VariantShown::rank, VariantShown::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(VariantShown.TYPE, VariantShown.STREAM_CODEC, (payload, ctx) -> {
            SHOWN.put(payload.entity(), payload.region());
            if (payload.rank() > 0) RANKS.put(payload.entity(), payload.rank());
            else RANKS.remove(payload.entity());
        });
    }
}
