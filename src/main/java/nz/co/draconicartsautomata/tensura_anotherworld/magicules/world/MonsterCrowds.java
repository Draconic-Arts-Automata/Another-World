package nz.co.draconicartsautomata.tensura_anotherworld.magicules.world;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.MagiculesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Crowd;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Keeps wild monsters from standing in one heap. Tensura's come by day and in the light too, so the open land always
 * held as many as a level allows: in the open there may only be a few near each other. And where a player died, the
 * wild ones leave and none come for a while, so that what was lost can be fetched.
 */
public final class MonsterCrowds {
    /** Ticks after a death from which, and until which, the monsters there leave; and blocks from a living player where none do. */
    private static final int LEAVE = 40, LEFT = 600, SEEN = 16;

    /** Where a player died, and when. */
    private record Grave(BlockPos at, long when) {
    }

    private static final class Watch {
        private final List<Grave> graves = new ArrayList<>();
        private Crowd crowd = new Crowd();
        private long looked = Long.MIN_VALUE;
    }

    private static final Map<ServerLevel, Watch> LEVELS = new WeakHashMap<>();

    private MonsterCrowds() {
    }

    private static Watch of(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, l -> new Watch());
    }

    /** Whether monsters keep away from a place because a player died there a moment ago. */
    static boolean quiet(ServerLevel level, BlockPos at) {
        int radius = MagiculesConfig.GRAVE_RADIUS.get();
        long since = level.getGameTime() - MagiculesConfig.GRAVE_MINUTES.get() * 1200L;
        for (Grave g : of(level).graves) if (g.when > since && near(g.at, at.getX(), at.getY(), at.getZ(), radius)) return true;
        return false;
    }

    private static boolean near(BlockPos grave, double x, double y, double z, int radius) {
        double dx = grave.getX() - x, dz = grave.getZ() - z;
        return dx * dx + dz * dz <= radius * radius && Math.abs(grave.getY() - y) <= radius;
    }

    /** A monster is about to come by itself: not into a crowd in the open, and not to a fresh grave. */
    public static void onSpawn(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || event.getEntity().getType().getCategory() != MobCategory.MONSTER
                || event.getResult() == MobSpawnEvent.PositionCheck.Result.FAIL) return;
        ServerLevel level = event.getLevel().getLevel();
        BlockPos at = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (quiet(level, at) || crowded(level, at)) event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    private static boolean crowded(ServerLevel level, BlockPos at) {
        int most = level.isDay() ? MagiculesConfig.CROWD_DAY.get() : MagiculesConfig.CROWD_NIGHT.get();
        // (under a roof or in a cave the level's own limit is enough, and a dark room built for monsters works as ever)
        if (at.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ())) return false;
        Watch watch = of(level);
        long now = level.getGameTime();
        if (now - watch.looked >= 20 || now < watch.looked) {
            watch.looked = now;
            watch.crowd = new Crowd();
            for (Entity e : level.getAllEntities()) if (e instanceof Mob m && m.isAlive() && m.getType().getCategory() == MobCategory.MONSTER) watch.crowd.add(m.getX(), m.getY(), m.getZ());
        }
        if (watch.crowd.full(at.getX(), at.getY(), at.getZ(), MagiculesConfig.CROWD_RADIUS.get(), most)) return true;
        watch.crowd.add(at.getX(), at.getY(), at.getZ());                          // (until the next look: the rest of its group comes now)
        return false;
    }

    public static void onDeath(LivingDeathEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer player && MagiculesConfig.GRAVE_MINUTES.get() > 0)
            of(player.serverLevel()).graves.add(new Grave(player.blockPosition(), player.serverLevel().getGameTime()));
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        Watch watch = LEVELS.get(level);
        if (watch == null || watch.graves.isEmpty()) return;
        long now = level.getGameTime();
        watch.graves.removeIf(g -> now - g.when > MagiculesConfig.GRAVE_MINUTES.get() * 1200L || now < g.when);
        int radius = MagiculesConfig.GRAVE_RADIUS.get();
        for (Grave g : watch.graves) {
            if (now - g.when < LEAVE || now - g.when > LEFT) continue;
            for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(g.at).inflate(radius), m -> wild(m) && near(g.at, m.getX(), m.getY(), m.getZ(), radius))) {
                if (level.hasNearbyAlivePlayer(mob.getX(), mob.getY(), mob.getZ(), SEEN)) continue;         // (somebody is still fighting it)
                level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(), 10, mob.getBbWidth() / 2, mob.getBbHeight() / 2, mob.getBbWidth() / 2, 0.02);
                mob.discard();
            }
        }
    }

    /** An ordinary monster that came by itself: nobody's, not named, not kept, not a dungeon's or a boss. */
    private static boolean wild(Mob mob) {
        if (!mob.isAlive() || mob.getType().getCategory() != MobCategory.MONSTER || Tracking.owner(mob) != null || MonsterBirths.named(mob) || mob.isLeashed()) return false;
        return mob.hasData(ModRegistries.BORN) || !mob.isPersistenceRequired() && !mob.requiresCustomPersistence()
                && (mob.getSpawnType() == MobSpawnType.NATURAL || mob.getSpawnType() == MobSpawnType.REINFORCEMENT || mob.getSpawnType() == MobSpawnType.JOCKEY);
    }
}
