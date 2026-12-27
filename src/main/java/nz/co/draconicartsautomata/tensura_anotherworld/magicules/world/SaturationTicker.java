package nz.co.draconicartsautomata.tensura_anotherworld.magicules.world;

import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.MagiculesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Absorption;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.ConversionRule;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Emanation;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura.TensuraBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Every {@code update_interval} ticks, per server level: sums the EP of the creatures in each loaded
 * chunk, moves each chunk's saturation towards its target and writes the change into Tensura's base
 * maximum. In dense chunks the metals the conversion rules name absorb magicules and turn once they hold enough.
 * Saturation only works on chunks that hold a strong creature or still carry some. For each block
 * the first rule (by id) whose {@code from} matches decides.
 */
public final class SaturationTicker {
    /** Loaded chunks that still carry saturation, per level. */
    private static final Map<ResourceKey<Level>, LongSet> SATURATED = new HashMap<>();

    /** Every loaded chunk, per level: land can be dense without a creature in it, and its density can change. */
    private static final Map<ResourceKey<Level>, LongSet> LOADED = new HashMap<>();

    private SaturationTicker() {
    }

    /** The least density any conversion rule asks for. */
    private static double leastDensity() {
        return Magicules.CONVERSIONS.all().values().stream().mapToDouble(ConversionRule::minDensity).min().orElse(Double.MAX_VALUE);
    }

    /** What each block turns by: the first rule (by id) that names it. */
    private static Map<Block, ConversionRule> bySource() {
        Map<Block, ConversionRule> out = new IdentityHashMap<>();
        Magicules.CONVERSIONS.all().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> e.getValue().from().blocks().forEach(block -> out.putIfAbsent(block, e.getValue())));
        return out;
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        if (event.isNewChunk()) steepNewChunk(chunk);
        if (chunk.getData(ModRegistries.SATURATION).offset() > 0) tracked(level).add(chunk.getPos().toLong());
        LOADED.computeIfAbsent(level.dimension(), k -> new LongOpenHashSet()).add(chunk.getPos().toLong());
    }

    /**
     * The metals of a freshly generated chunk have lain in its magicules for ages: each starts with a random part of what
     * {@code steeped_seconds} give there. The raw iron blocks of large veins in dense land are partly magic ore blocks,
     * in the densest (barren land, hell) partly magisteel ore, and the rest is on its way. Iron ore itself is never touched.
     */
    private static void steepNewChunk(LevelChunk chunk) {
        double load = TensuraBridge.effectiveMax(chunk);
        if (load < leastDensity()) return;
        Map<Block, ConversionRule> rules = bySource();
        List<Long> found = metals(chunk, rules, load);
        double most = Absorption.drawn(load, 1, MagiculesConfig.STEEPED_SECONDS.get(), MagiculesConfig.BLOCK_SHARE.get(), 1);
        if (found.isEmpty() || most <= 0) return;
        Absorption absorption = chunk.getData(ModRegistries.ABSORPTION);
        // chunks load on the server thread, but this may run for many at once: a source of its own per chunk
        RandomSource random = RandomSource.create(chunk.getPos().toLong() * 31 + 7);
        for (long key : found) {
            BlockPos pos = BlockPos.of(key);
            double held = random.nextDouble() * most;
            Block block = chunk.getBlockState(pos).getBlock(), next = block;
            // chained: raw iron -> magic ore -> magisteel ore where the load allows both and it has absorbed enough
            for (int hop = 0; hop < 3; hop++) {
                ConversionRule rule = rules.get(next);
                if (rule == null || rule.requiresAdjacent().isPresent() || !rule.absorbsAt(load) || held < rule.absorbs()) break;
                Optional<Block> target = rule.target();
                if (target.isEmpty()) break;
                held -= rule.absorbs();
                next = target.get();
            }
            if (next != block) chunk.setBlockState(pos, next.defaultBlockState(), false);
            ConversionRule rule = rules.get(next);
            if (rule != null && rule.absorbsAt(load)) absorption.put(key, held);
        }
        chunk.setUnsaved(true);
    }

    /** The blocks of a chunk that absorb magicules at this load. Sections without any are passed over by their palettes. */
    private static List<Long> metals(LevelChunk chunk, Map<Block, ConversionRule> rules, double load) {
        List<Long> out = new ArrayList<>();
        LevelChunkSection[] sections = chunk.getSections();
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(state -> absorbs(rules, state, load))) continue;
            int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int n = 0; n < 4096; n++) {
                int x = n & 15, y = n >> 8, z = n >> 4 & 15;
                if (absorbs(rules, section.getBlockState(x, y, z), load)) out.add(BlockPos.asLong(minX + x, baseY + y, minZ + z));
            }
        }
        return out;
    }

    private static boolean absorbs(Map<Block, ConversionRule> rules, BlockState state, double load) {
        ConversionRule rule = rules.get(state.getBlock());
        return rule != null && rule.absorbsAt(load);
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            tracked(level).remove(event.getChunk().getPos().toLong());
            LongSet loaded = LOADED.get(level.dimension());
            if (loaded != null) loaded.remove(event.getChunk().getPos().toLong());
        }
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            SATURATED.remove(level.dimension());
            LOADED.remove(level.dimension());
        }
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        int interval = MagiculesConfig.UPDATE_INTERVAL.get();
        absorb(level, interval);
        if (level.getGameTime() % interval == 0) update(level, interval);
    }

    /** Each dense chunk has its metals absorb once an interval, a few chunks every tick instead of all at once. */
    private static void absorb(ServerLevel level, int interval) {
        LongSet loaded = LOADED.get(level.dimension());
        if (loaded == null) return;
        LongList due = new LongArrayList();
        long turn = level.getGameTime() % interval;
        LongIterator keys = loaded.iterator();
        while (keys.hasNext()) {
            long key = keys.nextLong();
            if (Math.floorMod(HashCommon.mix(key), (long) interval) == turn) due.add(key);
        }
        if (due.isEmpty()) return;
        double least = leastDensity();
        Map<Block, ConversionRule> rules = bySource();
        for (long key : due) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk != null && level.shouldTickBlocksAt(key) && TensuraBridge.effectiveMax(chunk) >= least) absorb(level, chunk, rules, interval);
        }
    }

    private static LongSet tracked(ServerLevel level) {
        return SATURATED.computeIfAbsent(level.dimension(), k -> new LongOpenHashSet());
    }

    private static void update(ServerLevel level, int interval) {
        double minEp = MagiculesConfig.MIN_EP.get();
        Long2DoubleOpenHashMap epByChunk = new Long2DoubleOpenHashMap(), playersEp = new Long2DoubleOpenHashMap();
        List<Mob> grown = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof LivingEntity living && living.isAlive()) {
                double ep = TensuraBridge.ep(living);
                if (ep >= minEp) epByChunk.addTo(ChunkPos.asLong(living.blockPosition()), ep);
                if (ep >= minEp && living instanceof Player) playersEp.addTo(ChunkPos.asLong(living.blockPosition()), ep);
                if (living instanceof Mob mob) grown.add(mob);
            }
        }
        for (Mob mob : grown) DenseMagicules.monster(level, mob, interval / 20.0);
        MonsterBirths.update(level, grown);
        LongSet chunks = new LongOpenHashSet(epByChunk.keySet());
        chunks.addAll(tracked(level));

        long now = level.getGameTime();
        for (long key : chunks) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null) continue;
            saturate(level, chunk, epByChunk.get(key), epByChunk.get(key) - playersEp.get(key), now, interval);
        }
    }

    private static void saturate(ServerLevel level, LevelChunk chunk, double sumEp, double othersEp, long now, int interval) {
        Saturation old = chunk.getData(ModRegistries.SATURATION);
        long steps = old.lastUpdate() <= 0 ? 1 : Math.max(1, (now - old.lastUpdate()) / interval);
        MonsterBirths.share(chunk, othersEp, steps);
        double target = Emanation.target(sumEp, MagiculesConfig.MIN_EP.get(), MagiculesConfig.SCALE.get(),
                MagiculesConfig.EXPONENT.get());
        double next = Emanation.step(old.offset(), target, MagiculesConfig.GROWTH.get(), MagiculesConfig.DECAY.get(), steps);
        if (next == old.offset() && next == 0) return;
        setOffset(level, chunk, next, now);
    }

    /** Replaces this mod's offset in the chunk's base maximum; used by the ticker and the command. */
    public static double setOffset(ServerLevel level, LevelChunk chunk, double offset, long now) {
        Saturation old = chunk.getData(ModRegistries.SATURATION);
        double base = TensuraBridge.baseMax(chunk);
        double floor = TensuraBridge.baseMagicule();
        double rebased = Emanation.rebase(base, old.offset(), offset, floor, TensuraBridge.maximumMagicule());
        double withoutOld = base - old.offset() >= floor ? base - old.offset() : base;
        double applied = Math.max(0, rebased - withoutOld);
        TensuraBridge.setBaseMax(chunk, rebased);
        chunk.setData(ModRegistries.SATURATION, new Saturation(applied, now));
        chunk.setUnsaved(true);
        if (applied > 0) tracked(level).add(chunk.getPos().toLong());
        else tracked(level).remove(chunk.getPos().toLong());
        return applied;
    }

    /**
     * Every block a rule names draws on the chunk's magicules and turns once it holds what the rule asks. The more the
     * chunk holds the more each takes; many blocks share what the chunk gives, and it comes out of what it holds.
     */
    private static void absorb(ServerLevel level, LevelChunk chunk, Map<Block, ConversionRule> rules, int interval) {
        double load = TensuraBridge.effectiveMax(chunk);
        List<Long> found = metals(chunk, rules, load);
        found.removeIf(key -> {
            BlockPos pos = BlockPos.of(key);
            Optional<ConversionRule.BlockMatch> beside = rules.get(chunk.getBlockState(pos).getBlock()).requiresAdjacent();
            return beside.isPresent() && !touches(level, pos, beside.get());
        });
        Absorption absorption = chunk.getData(ModRegistries.ABSORPTION);
        if (found.isEmpty() && absorption.isEmpty()) return;
        absorption.keep(found);
        double each = Absorption.drawn(load, found.size(), interval / 20.0, MagiculesConfig.BLOCK_SHARE.get(), MagiculesConfig.CHUNK_SHARE.get());
        for (long key : found) {
            BlockPos pos = BlockPos.of(key);
            ConversionRule rule = rules.get(chunk.getBlockState(pos).getBlock());
            double held = absorption.held(key) + each;
            Optional<Block> target = rule.target();
            if (held < rule.absorbs() || target.isEmpty()) {
                absorption.put(key, Math.min(held, rule.absorbs()));
                continue;
            }
            absorption.put(key, 0);
            level.setBlock(pos, target.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        TensuraBridge.draw(chunk, each * found.size());
        chunk.setUnsaved(true);
    }

    /** What a block has absorbed and needs, or nothing if it doesn't absorb where it lies. */
    public static Optional<Progress> progress(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        ConversionRule rule = bySource().get(chunk.getBlockState(pos).getBlock());
        if (rule == null || rule.target().isEmpty()) return Optional.empty();
        return Optional.of(new Progress(chunk.getExistingData(ModRegistries.ABSORPTION).map(a -> a.held(pos.asLong())).orElse(0.0),
                rule.absorbs(), rule.minDensity(), rule.absorbsAt(TensuraBridge.effectiveMax(chunk)), rule.target().get()));
    }

    /** {@code active}: the land holds enough magicules for it now. */
    public record Progress(double held, double needed, double minDensity, boolean active, Block target) {
    }

    private static boolean touches(ServerLevel level, BlockPos pos, ConversionRule.BlockMatch match) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level.isLoaded(n) && match.matches(level.getBlockState(n))) return true;
        }
        return false;
    }
}
