package nz.co.draconicartsautomata.tensura_anotherworld.magicules.world;

import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.nations.world.RivalRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.MagiculesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Birth;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Emanation;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Variants;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Where magicules are dense they gather into monsters: low ones ({@link Birth}), but many. It happens around players, out
 * of their sight, in the open or in caves, and not where lamps burn, on a nation's land or by somebody's bed. They are
 * there while somebody is near, and dissolve again when nobody is; so there are never more than the settings allow.
 */
public final class MonsterBirths {
    /** Chunks around a player looked at, and tries at a place for each birth. */
    private static final int CHUNKS = 4, TRIES = 8;
    /** Blocks from a player: the nearest and the farthest a monster forms, and from where it dissolves. */
    private static final int NEAREST = 20, FARTHEST = 72, GONE = 96;
    /** Blocks from where players wake up, and from a rival's seat, that stay free. */
    private static final int HOME = 48, SEAT = 96;
    /** Light of lamps from which nothing forms. */
    private static final int LIT = 8;
    /** Ticks a born monster lasts where nobody has been. */
    private static final int LASTS = 6000;

    private MonsterBirths() {
    }

    // ---- how dense it is ---------------------------------------------------------------------------------------------

    /** Keeps what a chunk's creatures add without its players ({@code ep}: theirs alone), step for step with the whole. */
    static void share(LevelChunk chunk, double ep, long steps) {
        double was = chunk.getData(ModRegistries.OTHERS_SHARE);
        double next = Emanation.step(was, Emanation.target(ep, MagiculesConfig.MIN_EP.get(), MagiculesConfig.SCALE.get(), MagiculesConfig.EXPONENT.get()),
                MagiculesConfig.GROWTH.get(), MagiculesConfig.DECAY.get(), steps);
        if (next != was) chunk.setData(ModRegistries.OTHERS_SHARE, next);
    }

    /** What counts for births at a chunk: the densest of it and those next to it, players' own magicules left out. */
    public static double density(ServerLevel level, int x, int z) {
        double most = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x + dx, z + dz);
                if (chunk != null) most = Math.max(most, Birth.density(TensuraBridge.effectiveMax(chunk),
                        chunk.getData(ModRegistries.SATURATION).offset(), chunk.getData(ModRegistries.OTHERS_SHARE)));
            }
        }
        return most;
    }

    // ---- with each saturation update ---------------------------------------------------------------------------------

    static void update(ServerLevel level, List<Mob> mobs) {
        List<Mob> born = new ArrayList<>();
        long now = level.getGameTime();
        for (Mob mob : mobs) {
            if (!mob.hasData(ModRegistries.BORN) || !mob.isAlive()) continue;
            if (Tracking.owner(mob) != null || named(mob)) mob.removeData(ModRegistries.BORN);          // somebody's now
            else if (level.hasNearbyAlivePlayer(mob.getX(), mob.getY(), mob.getZ(), GONE)) {
                mob.setData(ModRegistries.BORN, now);
                born.add(mob);
            } else mob.discard();
        }
        if (!happen(level)) return;
        double least = MagiculesConfig.BIRTH_DENSITY.get();
        int most = MagiculesConfig.BORN_PER_PLAYER.get();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            List<LevelChunk> dense = new ArrayList<>();
            double densest = 0;
            for (int x = -CHUNKS; x <= CHUNKS; x++) {
                for (int z = -CHUNKS; z <= CHUNKS; z++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(player.chunkPosition().x + x, player.chunkPosition().z + z);
                    double here = chunk == null ? 0 : density(level, chunk.getPos().x, chunk.getPos().z);
                    if (here < least) continue;
                    dense.add(chunk);
                    densest = Math.max(densest, here);
                }
            }
            long around = born.stream().filter(m -> m.distanceToSqr(player) < GONE * GONE).count();
            int room = (int) Math.min(Birth.room(densest, least, most) - around, MagiculesConfig.BORN_AT_ONCE.get());
            for (int i = 0; i < room && born.size() < MagiculesConfig.BORN_IN_ALL.get(); i++) {
                LevelChunk chunk = dense.get(level.random.nextInt(dense.size()));
                i += Math.max(0, birth(level, player, chunk, born) - 1);
            }
        }
    }

    /** A few of a kind form somewhere in a chunk, if there is a fit place; how many. */
    private static int birth(ServerLevel level, ServerPlayer player, LevelChunk chunk, List<Mob> born) {
        double density = density(level, chunk.getPos().x, chunk.getPos().z);
        for (int i = 0; i < TRIES; i++) {
            BlockPos at = ground(level, chunk.getPos().getMinBlockX() + level.random.nextInt(16), chunk.getPos().getMinBlockZ() + level.random.nextInt(16),
                    player.getBlockY(), level.random.nextBoolean());
            if (at == null || !free(level, at)) continue;
            Birth kind = Birth.pick(Magicules.BIRTHS.all().values(), density, new Random(level.random.nextLong())).orElse(null);
            if (kind == null || kind.dark() && level.canSeeSky(at)) continue;
            int n = 0;
            for (int k = level.random.nextInt(kind.group()); k >= 0; k--) {
                BlockPos beside = n == 0 ? at : ground(level, at.getX() + level.random.nextInt(7) - 3, at.getZ() + level.random.nextInt(7) - 3, at.getY(), false);
                if (beside == null || beside.distManhattan(at) > 12) continue;
                Mob mob = form(level, kind.entity(), beside, MobSpawnType.EVENT);
                if (mob == null) continue;
                born.add(mob);
                n++;
            }
            if (n > 0) return n;
        }
        return 0;
    }

    /** Forms a monster out of magicules: a common one of its kind, marked as born; null if there is no room for it. */
    public static @Nullable Mob form(ServerLevel level, String entity, BlockPos at, MobSpawnType how) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(entity)).orElse(null);
        if (type == null || !level.noCollision(type.getSpawnAABB(at.getX() + 0.5, at.getY(), at.getZ() + 0.5)) || !(type.create(level) instanceof Mob mob)) return null;
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        common(level, mob);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(at), how, null);
        mob.setData(ModRegistries.BORN, level.getGameTime());
        mob.setPersistenceRequired();                                            // they go by our own count
        if (mob.isRemoved() || !level.addFreshEntity(mob)) return null;
        level.sendParticles(ParticleTypes.WITCH, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(), 30, mob.getBbWidth() / 2, mob.getBbHeight() / 2, mob.getBbWidth() / 2, 0.1);
        level.playSound(null, at, SoundEvents.SCULK_BLOCK_CHARGE, SoundSource.HOSTILE, 0.6F, 0.7F);
        return mob;
    }

    /** Settles that a new creature is an ordinary one of its kind, before anything else decides. */
    static void common(ServerLevel level, Mob mob) {
        if (!mob.getType().is(Variants.HAS_VARIANTS)) return;
        BlockPos at = mob.blockPosition();
        mob.setData(Variants.VARIANT, new Variants.Variant(Variants.Rank.COMMON,
                RacesConfig.REGIONAL_LOOKS.get() ? Variants.region(level.getBiome(at), at, level) : Variants.Region.NONE));
    }

    /** Whether somebody gave it a name (the titles of elites and champions are none). */
    static boolean named(Mob mob) {
        Component name = mob.getCustomName();
        return name != null && !(name.getContents() instanceof TranslatableContents t && t.getKey().startsWith("variant."));
    }

    // ---- where -------------------------------------------------------------------------------------------------------

    /** A place to stand at x, z near a height: on the surface if it is near and asked for, else the first floor below a random height. */
    private static @Nullable BlockPos ground(ServerLevel level, int x, int z, int near, boolean surface) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, near, z);
        if (!level.isLoaded(pos)) return null;
        if (surface) {
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(top - near) > 32) return null;
            return stands(level, pos.setY(top)) ? pos.immutable() : null;
        }
        int from = near + level.random.nextInt(25) - 8;
        for (int y = from; y > from - 24 && y > level.getMinBuildHeight(); y--) if (stands(level, pos.setY(y))) return pos.immutable();
        return null;
    }

    private static boolean stands(ServerLevel level, BlockPos pos) {
        BlockState at = level.getBlockState(pos), below = level.getBlockState(pos.below());
        return at.getFluidState().isEmpty() && at.getCollisionShape(level, pos).isEmpty() && below.isFaceSturdy(level, pos.below(), Direction.UP)
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
    }

    private static boolean free(ServerLevel level, BlockPos at) {
        if (level.getBrightness(LightLayer.BLOCK, at) >= LIT || level.isVillage(at) || MonsterCrowds.quiet(level, at)) return false;
        double nearest = Double.MAX_VALUE;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            nearest = Math.min(nearest, p.distanceToSqr(at.getCenter()));
            if (p.getRespawnPosition() != null && p.getRespawnDimension() == level.dimension() && p.getRespawnPosition().closerThan(at, HOME)) return false;
        }
        if (nearest < NEAREST * NEAREST || nearest > FARTHEST * FARTHEST) return false;
        if (level.dimension() == Level.OVERWORLD && level.getSharedSpawnPos().atY(at.getY()).closerThan(at, HOME)) return false;
        return !settled(level, at);
    }

    /** Whether a place is on a nation's land or in a rival's town. */
    static boolean settled(ServerLevel level, BlockPos at) {
        NationData data = NationData.get(level.getServer());
        for (NationRecord n : data.all()) if (n.dimension == level.dimension() && n.inTerritory(at)) return true;
        for (RivalRecord r : data.rivals()) if (r.dimension == level.dimension() && r.seat.atY(at.getY()).closerThan(at, SEAT)) return true;
        return false;
    }

    /** What was left behind when its place was put away is gone by the time somebody comes back. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Mob mob && mob.hasData(ModRegistries.BORN)
                && level.getGameTime() - mob.getData(ModRegistries.BORN) > LASTS) event.setCanceled(true);
    }

    /** Whether monsters may form in a level at all. */
    private static boolean happen(ServerLevel level) {
        return MagiculesConfig.BIRTHS.get() && level.getDifficulty() != Difficulty.PEACEFUL && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                && !MagiculesConfig.NO_BIRTHS.get().contains(level.dimension().location().toString());
    }

    /** The density from which monsters form in a level; 0: they never do. */
    public static double from(ServerLevel level) {
        return !happen(level) ? 0 : Magicules.BIRTHS.all().values().stream().mapToDouble(Birth::minDensity).min().stream()
                .map(least -> Math.max(least, MagiculesConfig.BIRTH_DENSITY.get())).findFirst().orElse(0);
    }
}
