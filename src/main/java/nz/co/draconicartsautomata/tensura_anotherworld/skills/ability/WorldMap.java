package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.ChunkSet;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.network.MapPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.UltimateSkill;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * World Map, Lord of Topography: a map of all the land anyone on the server has explored, and a way to any place on it the owner has been to.
 * The server draws the map as players go (a pixel for each 4 x 4 blocks, kept by regions of 512 x 512 blocks beside each world's data) and
 * notes where each has been, whether or not anyone holds the ultimate yet; what was explored before that isn't on it until someone passes by again.
 */
public final class WorldMap {
    /** Pixels along a chunk, chunks along a region, pixels along a region. */
    public static final int CELLS = 4, CHUNKS = 32, PIXELS = CELLS * CHUNKS;
    private static final int SIGHT = 8, PER_SECOND = 16;

    private WorldMap() {
    }

    /** The map's mode: opens it. The way costs {@code magicules} and rests {@code cooldown} ticks. */
    public record Travel(double cost, int rest) implements Ability {
        @Override
        public String id() {
            return "world_map";
        }

        @Override
        public double magicules() {
            return 0;                                               // looking is free; the way is paid for in go()
        }

        @Override
        public int cooldown() {
            return rest;
        }

        @Override
        public boolean use(Use use) {
            if (use.user() instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, new MapPayloads.Open(cost));
            return false;
        }
    }

    // --- what is kept --------------------------------------------------------------------------------------------------

    /** A region of a world's map: map colours (vanilla's packed ones), and which chunks are on it. */
    static final class Region extends SavedData {
        final byte[] colours;
        final long[] known;

        Region(byte[] colours, long[] known) {
            this.colours = colours;
            this.known = known;
        }

        static Factory<Region> factory() {
            return new Factory<>(() -> new Region(new byte[PIXELS * PIXELS], new long[ChunkSet.WORDS]), (tag, r) -> new Region(
                    Arrays.copyOf(tag.getByteArray("Colours"), PIXELS * PIXELS), Arrays.copyOf(tag.getLongArray("Known"), ChunkSet.WORDS)), null);
        }

        static String name(int x, int z) {
            return "tensura_anotherworld_map_" + x + "_" + z;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putByteArray("Colours", colours);
            tag.putLongArray("Known", known);
            return tag;
        }
    }

    /** Where one player has been in a world. */
    static final class Been extends SavedData {
        final ChunkSet chunks = new ChunkSet();

        static Been of(ServerLevel level, UUID who) {
            return level.getDataStorage().computeIfAbsent(new Factory<>(Been::new, Been::load, null), "tensura_anotherworld_been_" + who);
        }

        static Been load(CompoundTag tag, HolderLookup.Provider registries) {
            Been out = new Been();
            for (String key : tag.getAllKeys()) out.chunks.all().put(Long.parseLong(key), Arrays.copyOf(tag.getLongArray(key), ChunkSet.WORDS));
            return out;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            chunks.all().forEach((region, bits) -> tag.putLongArray(Long.toString(region), bits.clone()));
            return tag;
        }
    }

    // --- drawing it ----------------------------------------------------------------------------------------------------

    /** Once a second: each player's own ground afresh, and what is new in sight, nearest first. */
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 7) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            ServerLevel level = player.serverLevel();
            ChunkPos at = player.chunkPosition();
            Been been = Been.of(level, player.getUUID());
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (been.chunks.add(at.x + dx, at.z + dz)) been.setDirty();
            draw(level, at.x, at.z, true);
            int left = PER_SECOND;
            for (int r = 1; r <= SIGHT && left > 0; r++) {
                for (int i = -r; i < r && left > 0; i++) {
                    if (draw(level, at.x + i, at.z - r, false)) left--;
                    if (draw(level, at.x + r, at.z + i, false)) left--;
                    if (draw(level, at.x - i, at.z + r, false)) left--;
                    if (draw(level, at.x - r, at.z - i, false)) left--;
                }
            }
        }
    }

    /** Puts a loaded chunk on the map, if it isn't yet (or {@code again}); whether it did. */
    private static boolean draw(ServerLevel level, int x, int z, boolean again) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
        if (chunk == null) return false;
        Region region = level.getDataStorage().computeIfAbsent(Region.factory(), Region.name(x >> 5, z >> 5));
        int bit = ChunkSet.bit(x, z);
        if (ChunkSet.has(region.known, x, z) && !again) return false;
        boolean changed = !ChunkSet.has(region.known, x, z);
        for (int i = 0; i < CELLS; i++) {
            int north = Integer.MIN_VALUE;
            for (int j = 0; j < CELLS; j++) {
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos((x << 4) + i * 4 + 1, 0, (z << 4) + j * 4 + 1);
                byte colour = colour(level, chunk, pos, north);
                north = pos.getY();
                int p = ((z & 31) * CELLS + j) * PIXELS + (x & 31) * CELLS + i;
                changed |= region.colours[p] != colour;
                region.colours[p] = colour;
            }
        }
        region.known[bit >> 6] |= 1L << (bit & 63);
        if (changed) region.setDirty();
        return changed;
    }

    /** The colour of the ground at a place, lit like a vanilla map by its height against the one north of it; leaves {@code pos} on it. */
    private static byte colour(ServerLevel level, LevelChunk chunk, BlockPos.MutableBlockPos pos, int north) {
        int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
        if (level.dimensionType().hasCeiling()) {                    // under the roof: the first ground below open air
            y = Math.min(y, level.getMinBuildHeight() + level.getLogicalHeight() - 1);
            while (y > level.getMinBuildHeight() && !chunk.getBlockState(pos.setY(y)).isAir()) y--;
            while (y > level.getMinBuildHeight() && chunk.getBlockState(pos.setY(y)).isAir()) y--;
        }
        MapColor colour = MapColor.NONE;
        for (; y >= level.getMinBuildHeight(); y--) {
            BlockState state = chunk.getBlockState(pos.setY(y));
            colour = state.getMapColor(level, pos);
            if (colour != MapColor.NONE) break;
        }
        pos.setY(y);
        MapColor.Brightness light = north == Integer.MIN_VALUE || y == north ? MapColor.Brightness.NORMAL : y > north ? MapColor.Brightness.HIGH : MapColor.Brightness.LOW;
        return colour.getPackedId(light);
    }

    // --- looking and going ----------------------------------------------------------------------------------------------

    /** The player's instance of an ultimate with the map, and its mode; null without one. */
    private static @Nullable Use held(ServerPlayer player) {
        for (ManasSkillInstance i : SkillAPI.getSkillsFrom(player).getLearnedSkills()) {
            if (!(i.getSkill() instanceof UltimateSkill ultimate)) continue;
            List<Ability> modes = ultimate.def().modes();
            for (int m = 0; m < modes.size(); m++) if (modes.get(m) instanceof Travel) return new Use(player, i, m);
        }
        return null;
    }

    /** A region of the map of the world the player is in, as they asked for it. */
    public static void send(ServerPlayer player, int x, int z) {
        if (held(player) == null) return;
        ServerLevel level = player.serverLevel();
        Region region = level.getDataStorage().get(Region.factory(), Region.name(x, z));
        PacketDistributor.sendToPlayer(player, new MapPayloads.Region(x, z, region == null ? new byte[0] : region.colours.clone(),
                Been.of(level, player.getUUID()).chunks.region(x, z).clone()));
    }

    /** Takes the player to a place on the map of the world they are in, if they have been there. */
    public static void go(ServerPlayer player, int x, int z) {
        Use use = held(player);
        if (use == null || !player.isAlive()) return;
        Travel way = (Travel) ((UltimateSkill) use.instance().getSkill()).def().modes().get(use.mode());
        if (use.instance().onCoolDown(use.mode())) {
            use.fail("tensura_anotherworld.map.rests", use.instance().getCoolDown(use.mode()));
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!Been.of(level, player.getUUID()).chunks.contains(x >> 4, z >> 4)) {
            use.fail("tensura_anotherworld.map.never_been");
            return;
        }
        if (Spacetime.blocked(use)) return;
        Vec3 to = null;
        for (int[] off : new int[][]{{0, 0}, {4, 0}, {-4, 0}, {0, 4}, {0, -4}, {8, 8}, {-8, -8}, {8, -8}, {-8, 8}}) {
            int px = x + off[0], pz = z + off[1];
            LevelChunk chunk = level.getChunk(px >> 4, pz >> 4);
            int y = level.dimensionType().hasCeiling() ? player.getBlockY() : chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) + 1;
            to = Spacetime.safeSpot(level, px, Mth.clamp(y, level.getMinBuildHeight() + 1, level.getMinBuildHeight() + level.getLogicalHeight() - 2), pz);
            if (to != null) break;
        }
        if (to == null) {
            use.fail("tensura_anotherworld.spacetime.no_footing");
            return;
        }
        if (EnergyHelper.isOutOfEnergy(player, 0.0, way.cost())) return;
        Spacetime.arrive(use, level, to);
        use.instance().setCoolDown(Math.max(1, way.rest() / 20), use.mode());
        use.instance().addMasteryPoint(player);
        use.instance().markDirty();
    }
}
