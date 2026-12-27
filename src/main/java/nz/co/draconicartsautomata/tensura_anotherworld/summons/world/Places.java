package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Where in the overworld people call from: a village or hamlet for demons, a way out of the spirit labyrinth for spirits.
 * They are looked up the way {@code /locate} does it, but a little each tick and ahead of the call, so it needs nobody in the
 * overworld and nothing loaded there. The land itself is only made once a call is about to be answered.
 */
final class Places {
    /** What a caller stands in. */
    enum Sort {
        TROUBLED("troubled", 6_000, 6), ENTRANCE("labyrinth_entrances", 4_000, 6);

        private final TagKey<Structure> tag;
        private final int far;
        private final int rings;

        Sort(String tag, int far, int rings) {
            this.tag = TagKey.create(Registries.STRUCTURE, Races.id("summons/" + tag));
            this.far = far;
            this.rings = rings;
        }
    }

    /** @param middle the middle of its first piece: the village square, or the foot of the tree */
    record Place(ResourceLocation structure, BlockPos middle) {
        static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("structure").forGetter(Place::structure),
            BlockPos.CODEC.fieldOf("middle").forGetter(Place::middle)
        ).apply(i, Place::new));
    }

    private static final Logger LOG = LogUtils.getLogger();
    private static final int KEEPS = 8;
    private static final long NANOS_A_TICK = 2_000_000;
    private static final int RESTS = 20 * 300;
    private static final int GIVES_UP = 3;
    private static final Map<Sort, Search> SEARCHES = new EnumMap<>(Sort.class);
    private static final Map<Sort, Place> NEXT = new EnumMap<>(Sort.class);
    private static final Map<Sort, Long> NONE_UNTIL = new EnumMap<>(Sort.class);

    private Places() {
    }

    static void clear() {
        SEARCHES.clear();
        NEXT.clear();
        NONE_UNTIL.clear();
    }

    /** Where the next call of this sort comes from, or null while it is still being looked for. */
    @Nullable
    static Place next(ServerLevel over, Sort sort) {
        Place next = NEXT.get(sort);
        if (next != null || SEARCHES.containsKey(sort) || over.getGameTime() < NONE_UNTIL.getOrDefault(sort, 0L)) {
            return next;
        }
        List<Place> known = Known.of(over).places.get(sort);
        RandomSource random = over.getRandom();
        if (known.size() >= KEEPS || !known.isEmpty() && random.nextBoolean()) {
            NEXT.put(sort, known.get(random.nextInt(known.size())));
        } else {
            SEARCHES.put(sort, new Search(over, sort));
        }
        return NEXT.get(sort);
    }

    /** The place is used up: the next call comes from another. */
    static void taken(Sort sort) {
        NEXT.remove(sort);
    }

    /** Nobody could be put there after all. */
    static void forget(ServerLevel over, Sort sort, Place place) {
        LOG.info("Nobody can be called to {} at {}", place.structure(), place.middle());
        Known known = Known.of(over);
        if (known.places.get(sort).remove(place)) {
            known.setDirty();
        }
    }

    /** The same without waiting for it, for commands. */
    @Nullable
    static Place now(ServerLevel over, Sort sort) {
        NONE_UNTIL.remove(sort);
        while (next(over, sort) == null && SEARCHES.containsKey(sort)) {
            if (SEARCHES.get(sort).step()) {
                SEARCHES.remove(sort);
            }
        }
        return NEXT.get(sort);
    }

    static void tick() {
        long until = System.nanoTime() + NANOS_A_TICK;
        for (Search search : List.copyOf(SEARCHES.values())) {
            boolean over = false;
            while (!over && System.nanoTime() < until) {
                over = search.step();
            }
            if (over) {
                SEARCHES.remove(search.sort);
            }
        }
    }

    /** Rings of ever farther chunks around a spot of its own, looked at one by one. */
    private static final class Search {
        private final ServerLevel level;
        private final Sort sort;
        private final Map<RandomSpreadStructurePlacement, List<Holder<Structure>>> kinds = new HashMap<>();
        private final Deque<Candidate> ahead = new ArrayDeque<>();
        private ChunkPos from;
        private int ring;
        private int tries;

        private record Candidate(ChunkPos chunk, RandomSpreadStructurePlacement placement, List<Holder<Structure>> structures) {
        }

        private Search(ServerLevel level, Sort sort) {
            this.level = level;
            this.sort = sort;
            ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
            if (level.getServer().getWorldData().worldGenOptions().generateStructures()) {
                level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(sort.tag).ifPresent(all -> {
                    for (Holder<Structure> structure : all) {
                        for (StructurePlacement placement : state.getPlacementsForStructure(structure)) {
                            if (placement instanceof RandomSpreadStructurePlacement spread) {
                                kinds.computeIfAbsent(spread, p -> new ArrayList<>()).add(structure);
                            }
                        }
                    }
                });
            }
            start();
        }

        private void start() {
            RandomSource random = level.getRandom();
            double turn = random.nextDouble() * Math.PI * 2;
            double far = Math.min(sort.far, level.getWorldBorder().getSize() / 3) * Math.sqrt(random.nextDouble());
            BlockPos spawn = level.getSharedSpawnPos();
            from = new ChunkPos(spawn.offset((int) (Math.cos(turn) * far), 0, (int) (Math.sin(turn) * far)));
            ring = 0;
        }

        /** Looks at one chunk; true once the search is over, whatever came of it. */
        private boolean step() {
            if (kinds.isEmpty()) {
                return none();
            }
            if (ahead.isEmpty()) {
                if (ring > sort.rings) {
                    if (++tries >= GIVES_UP) {
                        return none();
                    }
                    start();
                }
                fill();
                ring++;
                return false;
            }
            Candidate c = ahead.poll();
            if (!level.getWorldBorder().isWithinBounds(c.chunk)) {
                return false;
            }
            for (Holder<Structure> structure : c.structures) {
                if (level.structureManager().checkStructurePresence(c.chunk, structure.value(), c.placement, false) == StructureCheckResult.START_NOT_PRESENT) {
                    continue;
                }
                StructureStart start = level.structureManager().getStartForStructure(SectionPos.bottomOf(level.getChunk(c.chunk.x, c.chunk.z,
                    ChunkStatus.STRUCTURE_STARTS)), structure.value(), level.getChunk(c.chunk.x, c.chunk.z, ChunkStatus.STRUCTURE_STARTS));
                if (start != null && start.isValid()) {
                    Place place = new Place(structure.unwrapKey().orElseThrow().location(), start.getPieces().getFirst().getBoundingBox().getCenter());
                    Known.of(level).add(sort, place);
                    NEXT.put(sort, place);
                    return true;
                }
            }
            return false;
        }

        private void fill() {
            long seed = level.getChunkSource().getGeneratorState().getLevelSeed();
            kinds.forEach((placement, structures) -> {
                for (int x = -ring; x <= ring; x++) {
                    for (int z = -ring; z <= ring; z++) {
                        if (Math.max(Math.abs(x), Math.abs(z)) == ring) {
                            ahead.add(new Candidate(placement.getPotentialStructureChunk(seed, from.x + x * placement.spacing(), from.z + z * placement.spacing()),
                                placement, structures));
                        }
                    }
                }
            });
        }

        /** Nothing far and wide: one of those known is taken, or it is tried again later. */
        private boolean none() {
            List<Place> known = Known.of(level).places.get(sort);
            if (known.isEmpty()) {
                NONE_UNTIL.put(sort, level.getGameTime() + RESTS);
            } else {
                NEXT.put(sort, known.get(level.getRandom().nextInt(known.size())));
            }
            return true;
        }
    }

    /** The places found so far, saved with the overworld: people there may call again. */
    private static final class Known extends SavedData {
        private static final SavedData.Factory<Known> FACTORY = new SavedData.Factory<>(Known::new, Known::load);
        private final Map<Sort, List<Place>> places = new EnumMap<>(Sort.class);

        private Known() {
            for (Sort sort : Sort.values()) {
                places.put(sort, new ArrayList<>());
            }
        }

        private static Known of(ServerLevel over) {
            return over.getDataStorage().computeIfAbsent(FACTORY, "tensura_anotherworld_callers");
        }

        private static Known load(CompoundTag tag, HolderLookup.Provider registries) {
            Known known = new Known();
            for (Sort sort : Sort.values()) {
                for (Tag t : tag.getList(sort.name(), Tag.TAG_COMPOUND)) {
                    Place.CODEC.parse(NbtOps.INSTANCE, t).result().ifPresent(known.places.get(sort)::add);
                }
            }
            return known;
        }

        private void add(Sort sort, Place place) {
            if (!places.get(sort).contains(place)) {
                places.get(sort).add(place);
                setDirty();
            }
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            places.forEach((sort, all) -> {
                ListTag list = new ListTag();
                all.forEach(p -> Place.CODEC.encodeStart(NbtOps.INSTANCE, p).result().ifPresent(list::add));
                tag.put(sort.name(), list);
            });
            return tag;
        }
    }
}
