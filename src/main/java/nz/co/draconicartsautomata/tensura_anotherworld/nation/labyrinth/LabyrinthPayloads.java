package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import nz.co.draconicartsautomata.tensura_anotherworld.TensuraAnotherWorld;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Stretch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;
import java.util.UUID;

/** The labyrinth's gate: the server says what is to be seen at it, the client who goes in where. */
public final class LabyrinthPayloads {
    private LabyrinthPayloads() {
    }

    /** Somebody who just went in and can still be joined; {@code left}: seconds. */
    public record Party(UUID run, String who, int floor, int left) {
        static final Codec<Party> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("run").forGetter(Party::run), Codec.STRING.fieldOf("who").forGetter(Party::who),
                Codec.INT.fieldOf("floor").forGetter(Party::floor), Codec.INT.fieldOf("left").forGetter(Party::left)).apply(i, Party::new));
    }

    /**
     * Server to client: opens the gate's screen.
     *
     * @param passed the deepest floor the player passed here
     * @param next   what the keeper is about
     * @param starts floors they may begin at
     * @param magicules how dense they are at the gate
     */
    public record Open(BlockPos gate, String nation, int floors, int passed, Component next, List<Integer> starts, List<Party> parties,
                       List<Labyrinths.Entry> board, double magicules) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, "nation/labyrinth_open"));
        private static final Codec<Open> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("gate").forGetter(Open::gate), Codec.STRING.fieldOf("nation").forGetter(Open::nation),
                Codec.INT.fieldOf("floors").forGetter(Open::floors), Codec.INT.fieldOf("passed").forGetter(Open::passed),
                ComponentSerialization.CODEC.fieldOf("next").forGetter(Open::next), Codec.INT.listOf().fieldOf("starts").forGetter(Open::starts),
                Party.CODEC.listOf().fieldOf("parties").forGetter(Open::parties), Labyrinths.Entry.CODEC.listOf().fieldOf("board").forGetter(Open::board),
                Codec.DOUBLE.fieldOf("magicules").forGetter(Open::magicules))
                .apply(i, Open::new));
        static final StreamCodec<ByteBuf, Open> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: in at a floor. */
    public record Enter(BlockPos gate, int floor) implements CustomPacketPayload {
        public static final Type<Enter> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, "nation/labyrinth_enter"));
        static final StreamCodec<ByteBuf, Enter> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Enter::gate, ByteBufCodecs.VAR_INT, Enter::floor, Enter::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: in after a party. */
    public record Join(BlockPos gate, UUID run) implements CustomPacketPayload {
        public static final Type<Join> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, "nation/labyrinth_join"));
        static final StreamCodec<ByteBuf, Join> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Join::gate, UUIDUtil.STREAM_CODEC, Join::run, Join::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server to client: Ramiris speaks.
     *
     * @param wishes what she asks for
     * @param answer what the player can say to it ({@code screen.tensura_anotherworld.ramiris.<answer>}); empty: nothing
     */
    public record Talk(int her, List<Component> lines, List<Stretch.Amount> wishes, String answer) implements CustomPacketPayload {
        public static final Type<Talk> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, "nation/ramiris_talk"));
        private static final Codec<Talk> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("her").forGetter(Talk::her), ComponentSerialization.CODEC.listOf().fieldOf("lines").forGetter(Talk::lines),
                Stretch.Amount.CODEC.listOf().fieldOf("wishes").forGetter(Talk::wishes), Codec.STRING.fieldOf("answer").forGetter(Talk::answer)).apply(i, Talk::new));
        static final StreamCodec<ByteBuf, Talk> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: the answer to it. */
    public record Answer(int her, String answer) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, "nation/ramiris_answer"));
        static final StreamCodec<ByteBuf, Answer> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Answer::her, ByteBufCodecs.stringUtf8(16), Answer::answer, Answer::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Open.TYPE, Open.STREAM_CODEC, (payload, ctx) -> LabyrinthScreen.open(payload));
        registrar.playToClient(Talk.TYPE, Talk.STREAM_CODEC, (payload, ctx) -> RamirisScreen.open(payload));
        registrar.playToServer(Answer.TYPE, Answer.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer p) Hostess.answered(p, payload.her(), payload.answer());
        });
        registrar.playToServer(Enter.TYPE, Enter.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer p) Labyrinth.enter(p, payload.gate(), payload.floor());
        });
        registrar.playToServer(Join.TYPE, Join.STREAM_CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer p) Labyrinth.join(p, payload.gate(), payload.run());
        });
    }
}
