package nz.co.draconicartsautomata.tensura_anotherworld.races.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HamletStructure;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HouseLayout;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HousePiece;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

/**
 * A place in a region of the Spirit World: one of {@code centres}, and {@code count} of {@code houses} around it, on the
 * land - or, {@code aloft} blocks above the highest land there, an isle of its own. The land is broken, so it looks for
 * ground at a few spots around its chunk.
 */
public class SpiritPlaceStructure extends Structure {
    public static final MapCodec<SpiritPlaceStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            StringRepresentable.fromEnum(Affinity::values).fieldOf("element").forGetter(p -> p.element),
            HouseLayout.CODEC.listOf(1, 16).fieldOf("centres").forGetter(p -> p.centres),
            HouseLayout.CODEC.listOf().optionalFieldOf("houses", List.of()).forGetter(p -> p.houses),
            IntProvider.codec(0, 12).optionalFieldOf("count", ConstantInt.of(0)).forGetter(p -> p.count),
            Codec.intRange(0, 48).optionalFieldOf("radius", 0).forGetter(p -> p.radius),
            Codec.STRING.optionalFieldOf("loot", "").forGetter(p -> p.loot),
            Codec.intRange(0, 100).optionalFieldOf("aloft", 0).forGetter(p -> p.aloft)
    ).apply(i, SpiritPlaceStructure::new));
    /** Where it looks for ground, from the chunk's middle; an isle over no land at all hangs at this height; none reaches above the last. */
    private static final int[][] SPOTS = {{0, 0}, {20, 0}, {-20, 0}, {0, 20}, {0, -20}, {20, 20}, {-20, -20}, {20, -20}, {-20, 20}};
    private static final int OPEN_SKY = 100, HIGHEST = 250;

    private final Affinity element;
    private final List<HouseLayout> centres, houses;
    private final IntProvider count;
    private final int radius, aloft;
    private final String loot;

    SpiritPlaceStructure(StructureSettings settings, Affinity element, List<HouseLayout> centres, List<HouseLayout> houses, IntProvider count, int radius,
                         String loot, int aloft) {
        super(settings);
        this.element = element;
        this.centres = centres;
        this.houses = houses;
        this.count = count;
        this.radius = radius;
        this.loot = loot;
        this.aloft = aloft;
    }

    @Override
    public StructureType<?> type() {
        return SpiritPlaces.PLACE.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        HouseLayout centre = centres.get(ctx.random().nextInt(centres.size()));
        if (aloft > 0) {
            BlockPos at = above(ctx, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), centre);
            return at == null ? Optional.empty() : Optional.of(new GenerationStub(at, b -> pieces(b, ctx, centre, at)));
        }
        for (int[] spot : SPOTS) {
            int x = chunk.getMiddleBlockX() + spot[0], z = chunk.getMiddleBlockZ() + spot[1];
            Integer y = HamletStructure.ground(ctx, x - centre.width() / 2, z - centre.depth() / 2, centre.width(), centre.depth());
            if (y != null) return Optional.of(new GenerationStub(new BlockPos(x, y, z), b -> pieces(b, ctx, centre, new BlockPos(x, y, z))));
        }
        return Optional.empty();
    }

    /** The place of an isle over x, z: clear of the land under it and its edges; null if that is too high. */
    private BlockPos above(GenerationContext ctx, int x, int z, HouseLayout isle) {
        int land = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                land = Math.max(land, ctx.chunkGenerator().getFirstOccupiedHeight(x + dx * isle.width() / 2, z + dz * isle.depth() / 2,
                        Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState()));
            }
        }
        int y = Math.max(land + aloft, OPEN_SKY);
        return y + isle.height() > HIGHEST ? null : new BlockPos(x, y, z);
    }

    private void pieces(StructurePiecesBuilder builder, GenerationContext ctx, HouseLayout centre, BlockPos at) {
        RandomSource random = ctx.random();
        builder.addPiece(new SpiritPiece(centre, element, loot, aloft > 0, Rotation.getRandom(random), at.offset(-(centre.width() / 2), 0, -(centre.depth() / 2))));
        int n = houses.isEmpty() ? 0 : count.sample(random);
        float start = random.nextFloat() * Mth.TWO_PI;
        for (int i = 0; i < n; i++) {
            float angle = start + i * Mth.TWO_PI / n + (random.nextFloat() - 0.5F) * 0.4F;
            int dist = radius + random.nextInt(4);
            int dx = Math.round(Mth.cos(angle) * dist), dz = Math.round(Mth.sin(angle) * dist);
            Rotation rotation = HamletStructure.facingMiddle(dx, dz);
            HouseLayout house = houses.get(i % houses.size());
            boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
            int w = turned ? house.depth() : house.width(), d = turned ? house.width() : house.depth();
            int minX = at.getX() + dx - w / 2, minZ = at.getZ() + dz - d / 2;
            Integer floor = HamletStructure.ground(ctx, minX, minZ, w, d);
            if (floor == null) continue;
            BlockPos min = new BlockPos(minX, floor, minZ);
            BoundingBox box = HousePiece.box(house, rotation, min).inflatedBy(1);
            if (builder.findCollisionPiece(box) != null) continue;
            builder.addPiece(new SpiritPiece(house, element, loot, false, rotation, min));
        }
    }
}
