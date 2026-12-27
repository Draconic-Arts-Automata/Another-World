package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.tensura.data.TensuraRaceTags;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Elements;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.bus.api.IEventBus;

/**
 * The Spirit World: where elementals come into being, a world of floating land in seven regions, one per element,
 * reached only through the Dwelling of the Elementals - and only by spiritual bodies (spirit-bodied races, or a body
 * made spiritual by a skill). Tensura counts it among its spiritual worlds (a mixin), so spiritual bodies are strong
 * and safe there. Where you came in is kept, and the gate you arrive by (one is raised if none stands near) takes you back.
 */
public final class SpiritWorld {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, Races.id("spirit_world"));
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Races.MOD_ID);

    /** Where a traveller came in from. */
    public record Return(ResourceKey<Level> dimension, BlockPos pos) {
        static final Codec<Return> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Return::dimension),
                BlockPos.CODEC.fieldOf("pos").forGetter(Return::pos)
        ).apply(i, Return::new));
    }

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Optional<Return>>> RETURN = ATTACHMENTS.register("spirit_return",
            () -> AttachmentType.<Optional<Return>>builder(Optional::empty).serialize(Return.CODEC.optionalFieldOf("at").codec()).copyOnDeath().build());

    /** Height a landing platform is raised at when no land is near. */
    static final int PLATFORM_Y = 100;

    private SpiritWorld() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> Crossings.tick());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> Crossings.clear());
    }

    public static ResourceKey<Biome> region(Affinity a) {
        return ResourceKey.create(Registries.BIOME, Races.id("spirit_" + a.getSerializedName()));
    }

    public static BlockState platform() {
        return RacesBlocks.SPIRIT_ROCK.get().defaultBlockState();
    }

    /** A spiritual body: a spirit-bodied race, or a body made spiritual. */
    public static boolean spiritual(LivingEntity entity) {
        if (TensuraStorages.getExistenceFrom(entity).isSpiritualForm()) return true;
        return RaceAPI.getRaceFrom(entity).getRace().map(r -> r.is(TensuraRaceTags.SPIRITUAL)).orElse(false);
    }

    /**
     * Using a gate: into the Spirit World (as soon as the land there stands, {@link Crossings}), or from inside back
     * where you came from.
     */
    public static boolean travel(ServerPlayer player) {
        if (player.level().dimension() == LEVEL) {
            leave(player);
            return true;
        }
        if (!spiritual(player)) {
            player.displayClientMessage(Component.translatable("message.tensura_anotherworld.gate_refused"), true);
            return false;
        }
        ServerLevel spirit = player.server.getLevel(LEVEL);
        if (spirit == null) return false;
        if (Crossings.crossing(player)) return true;                                   // on the way already
        player.displayClientMessage(Component.translatable("message.tensura_anotherworld.gate_opening"), true);
        Return from = new Return(player.level().dimension(), player.blockPosition());
        Crossings.start(player, spirit, from.pos(), true, landing -> {
            if (!spiritual(player)) {
                player.displayClientMessage(Component.translatable("message.tensura_anotherworld.gate_refused"), true);
                return;
            }
            player.setData(RETURN, Optional.of(from));
            gateNear(spirit, landing);
            go(player, spirit, landing);
        });
        return true;
    }

    /** Whether a gate is opening for a player (the land beyond still being made). */
    public static boolean crossing(ServerPlayer player) {
        return Crossings.crossing(player);
    }

    private static void leave(ServerPlayer player) {
        Optional<Return> back = player.getData(RETURN);
        ServerLevel to = back.map(r -> player.server.getLevel(r.dimension())).orElse(null);
        BlockPos pos;
        if (to == null) {
            to = player.server.overworld();
            BlockPos spawn = to.getSharedSpawnPos();
            pos = to.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn);
        } else {
            pos = back.get().pos();
        }
        player.setData(RETURN, Optional.empty());
        go(player, to, pos);
    }

    private static void go(ServerPlayer player, ServerLevel to, BlockPos pos) {
        player.teleportTo(to, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), player.getXRot());
        to.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    /** The platform of a landing where no land is near. */
    static void raise(ServerLevel level, BlockPos landing) {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) level.setBlockAndUpdate(landing.offset(dx, -1, dz), platform());
    }

    /** A gate back stands near every landing. */
    private static void gateNear(ServerLevel level, BlockPos at) {
        boolean near = BlockPos.betweenClosedStream(at.offset(-8, -4, -8), at.offset(8, 4, 8))
                .anyMatch(p -> level.getBlockState(p).is(RacesBlocks.SPIRIT_GATE.get()));
        if (!near) level.setBlockAndUpdate(at.offset(2, 0, 0), RacesBlocks.SPIRIT_GATE.get().defaultBlockState());
    }

    /**
     * A new elemental forms: somewhere in the Spirit World, in a region of a random element - it is moved there (once
     * that land stands) and takes that region's element; where it is, if no region could be found.
     */
    public static void formAnywhere(ServerPlayer player) {
        if (Crossings.crossing(player)) return;
        ServerLevel level = player.serverLevel();
        Affinity wanted = Affinity.values()[player.getRandom().nextInt(Affinity.values().length)];
        BlockPos start = player.blockPosition().offset(player.getRandom().nextInt(4001) - 2000, 0, player.getRandom().nextInt(4001) - 2000);
        Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(b -> b.is(region(wanted)), start, 2400, 32, 64);
        if (found == null) {
            Elements.formed(player, Elements.byLand(level.getBiome(player.blockPosition()), player.blockPosition(), level));
            return;
        }
        Crossings.start(player, level, found.getFirst(), false, landing -> {
            gateNear(level, landing);
            go(player, level, landing);
            Elements.formed(player, Elements.byLand(level.getBiome(landing), landing, level));
        });
    }
}
