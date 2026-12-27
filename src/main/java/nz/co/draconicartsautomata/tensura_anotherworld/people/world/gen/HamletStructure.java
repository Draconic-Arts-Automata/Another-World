package nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.tensura_anotherworld.people.People;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A hamlet: a few houses of one race around a middle (a well, a fire), each house a family - a couple and their
 * children. The houses stand on the ground where they are, doors to the middle; one that would stand in water, on a
 * steep slope or on another is left out. Dry land only.
 */
public class HamletStructure extends Structure {
    public static final MapCodec<HamletStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("race").forGetter(h -> h.race),
            HouseLayout.CODEC.fieldOf("centre").forGetter(h -> h.centre),
            HouseLayout.CODEC.listOf().fieldOf("houses").forGetter(h -> h.houses),
            IntProvider.codec(1, 12).fieldOf("count").forGetter(h -> h.count),
            Codec.intRange(4, 48).fieldOf("radius").forGetter(h -> h.radius),
            Codec.STRING.listOf().optionalFieldOf("professions", List.of()).forGetter(h -> h.professions)
    ).apply(i, HamletStructure::new));
    /** Most a house's corners may differ in height. */
    private static final int STEEPEST = 4;

    private final String race;
    private final HouseLayout centre;
    private final List<HouseLayout> houses;
    private final IntProvider count;
    private final int radius;
    /** Trades a house's first adult may follow (villager professions); none if empty. */
    private final List<String> professions;

    HamletStructure(StructureSettings settings, String race, HouseLayout centre, List<HouseLayout> houses, IntProvider count, int radius,
                    List<String> professions) {
        super(settings);
        this.race = race;
        this.centre = centre;
        this.houses = houses;
        this.count = count;
        this.radius = radius;
        this.professions = professions;
    }

    @Override
    public StructureType<?> type() {
        return People.HAMLET.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        Integer y = ground(ctx, x - centre.width() / 2, z - centre.depth() / 2, centre.width(), centre.depth());
        if (y == null) return Optional.empty();
        return Optional.of(new GenerationStub(new BlockPos(x, y, z), b -> pieces(b, ctx, x, y, z)));
    }

    private void pieces(StructurePiecesBuilder builder, GenerationContext ctx, int x, int y, int z) {
        RandomSource random = ctx.random();
        builder.addPiece(new HousePiece(centre, race, "", "", Rotation.getRandom(random), new BlockPos(x - centre.width() / 2, y, z - centre.depth() / 2)));
        int n = count.sample(random);
        float start = random.nextFloat() * Mth.TWO_PI;
        for (int i = 0; i < n; i++) {
            float angle = start + i * Mth.TWO_PI / n + (random.nextFloat() - 0.5F) * 0.4F;
            int dist = radius + random.nextInt(5);
            int dx = Math.round(Mth.cos(angle) * dist), dz = Math.round(Mth.sin(angle) * dist);
            Rotation rotation = facingMiddle(dx, dz);
            HouseLayout layout = houses.get(random.nextInt(houses.size()));
            boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
            int w = turned ? layout.depth() : layout.width(), d = turned ? layout.width() : layout.depth();
            int minX = x + dx - w / 2, minZ = z + dz - d / 2;
            Integer floor = ground(ctx, minX, minZ, w, d);
            if (floor == null) continue;
            BlockPos min = new BlockPos(minX, floor, minZ);
            BoundingBox box = HousePiece.box(layout, rotation, min).inflatedBy(1);
            if (builder.findCollisionPiece(box) != null) continue;
            String trade = professions.isEmpty() ? "" : professions.get(random.nextInt(professions.size()));
            builder.addPiece(new HousePiece(layout, race, new UUID(random.nextLong(), random.nextLong()).toString(), trade, rotation, min));
        }
    }

    /** The turn that puts a house's door (drawn south) toward the middle, from the house's offset. */
    public static Rotation facingMiddle(int dx, int dz) {
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90;   // door west / east
        return dz > 0 ? Rotation.CLOCKWISE_180 : Rotation.NONE;                                                       // door north / south
    }

    /** The floor height for a footprint: its highest corner - or null over water, over nothing, or on ground too steep. */
    public static @Nullable Integer ground(GenerationContext ctx, int minX, int minZ, int w, int d) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int[] c : new int[][]{{minX, minZ}, {minX + w - 1, minZ}, {minX, minZ + d - 1}, {minX + w - 1, minZ + d - 1}, {minX + w / 2, minZ + d / 2}}) {
            int surface = ctx.chunkGenerator().getFirstOccupiedHeight(c[0], c[1], Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
            int solid = ctx.chunkGenerator().getFirstOccupiedHeight(c[0], c[1], Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
            if (surface != solid || solid <= ctx.heightAccessor().getMinBuildHeight()) return null;      // water over it, or no land
            lo = Math.min(lo, solid);
            hi = Math.max(hi, solid);
        }
        return hi - lo > STEEPEST ? null : hi;
    }
}
