package nz.co.draconicartsautomata.tensura_anotherworld.races.world.gen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LairShape;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonKind;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * A True Dragon's lair ({@link LairShape}). There is one of each in a world, so it never fails to find its place: it stands on
 * whatever is there, sea too; in the Nether above the lava, in the End it hangs. Rings all begin on the same bearing, so the
 * frost dragon's has two places, and only the one away from the storm's is used.
 */
public class LairStructure extends Structure {
    public static final MapCodec<LairStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i),
            DragonKind.CODEC.fieldOf("dragon").forGetter(s -> s.dragon)).apply(i, LairStructure::new));
    private static final int HIGHEST = 200, OVER_LAVA = 8, HANGS = 62;
    private final DragonKind dragon;

    public LairStructure(StructureSettings settings, DragonKind dragon) {
        super(settings);
        this.dragon = dragon;
    }

    @Override
    public StructureType<?> type() {
        return SpiritPlaces.LAIR.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        if (dragon == DragonKind.FROST && stormward(ctx.seed(), x, z)) return Optional.empty();
        int[] land = new int[9];
        for (int i = 0; i < 9; i++) {
            land[i] = ctx.chunkGenerator().getFirstFreeHeight(x + (i % 3 - 1) * LairShape.FLOOR, z + (i / 3 - 1) * LairShape.FLOOR, Heightmap.Types.WORLD_SURFACE_WG,
                    ctx.heightAccessor(), ctx.randomState());
        }
        Arrays.sort(land);
        int sea = ctx.chunkGenerator().getSeaLevel(), y = switch (dragon) {
            case STORM, FROST -> Math.min(Math.max(land[6], sea + 3), HIGHEST);
            case FLAME -> sea + OVER_LAVA;
            case STAR -> Math.max(land[6], HANGS);
        };
        BlockPos at = new BlockPos(x, y, z);
        long seed = ctx.random().nextLong();
        return Optional.of(new GenerationStub(at, b -> b.addPiece(new LairPiece(at, seed, dragon))));
    }

    /** On the side of the world the rings' first places are on ({@code ChunkGeneratorStructureState.generateRingPositions}). */
    private static boolean stormward(long seed, int x, int z) {
        double a = RandomSource.create(seed).nextDouble() * Math.PI * 2;
        return Math.cos(a) * x + Math.sin(a) * z > 0;
    }
}
