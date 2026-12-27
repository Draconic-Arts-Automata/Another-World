package nz.co.draconicartsautomata.tensura_anotherworld.story.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HamletStructure;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HouseLayout;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HousePiece;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

/** Vell: the hall over its cellar in the middle, and two rings of empty houses that look at it. */
public class VellStructure extends Structure {
    public static final MapCodec<VellStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i),
            HouseLayout.CODEC.fieldOf("hall").forGetter(v -> v.hall),
            Codec.intRange(0, 16).fieldOf("cellar").forGetter(v -> v.cellar),
            HouseLayout.CODEC.listOf().fieldOf("houses").forGetter(v -> v.houses)).apply(i, VellStructure::new));
    private static final int[][] RINGS = {{7, 19}, {11, 34}};

    private final HouseLayout hall;
    private final int cellar;
    private final List<HouseLayout> houses;

    VellStructure(StructureSettings settings, HouseLayout hall, int cellar, List<HouseLayout> houses) {
        super(settings);
        this.hall = hall;
        this.cellar = cellar;
        this.houses = houses;
    }

    @Override
    public StructureType<?> type() {
        return Story.VELL.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        Integer y = HamletStructure.ground(ctx, x - hall.width() / 2, z - hall.depth() / 2, hall.width(), hall.depth());
        if (y == null) {
            return Optional.empty();
        }
        int good = 0;
        for (int[] c : new int[][]{{24, 0}, {-24, 0}, {0, 24}, {0, -24}}) {
            if (HamletStructure.ground(ctx, x + c[0] - 4, z + c[1] - 4, 8, 8) != null) {
                good++;
            }
        }
        if (good < 3) {
            return Optional.empty();
        }
        return Optional.of(new GenerationStub(new BlockPos(x, y, z), b -> pieces(b, ctx, x, y, z)));
    }

    private void pieces(StructurePiecesBuilder builder, GenerationContext ctx, int x, int y, int z) {
        RandomSource random = ctx.random();
        builder.addPiece(new VellPiece(hall, false, Rotation.getRandom(random), new BlockPos(x - hall.width() / 2, y - cellar, z - hall.depth() / 2)));
        int turn = 0;
        for (int[] ring : RINGS) {
            float start = random.nextFloat() * Mth.TWO_PI;
            for (int i = 0; i < ring[0]; i++) {
                float angle = start + i * Mth.TWO_PI / ring[0] + (random.nextFloat() - 0.5F) * 0.25F;
                int dist = ring[1] + random.nextInt(4);
                int dx = Math.round(Mth.cos(angle) * dist);
                int dz = Math.round(Mth.sin(angle) * dist);
                Rotation rotation = HamletStructure.facingMiddle(dx, dz);
                HouseLayout layout = houses.get(turn++ % houses.size());
                boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
                int w = turned ? layout.depth() : layout.width();
                int d = turned ? layout.width() : layout.depth();
                Integer floor = HamletStructure.ground(ctx, x + dx - w / 2, z + dz - d / 2, w, d);
                if (floor != null) {
                    BlockPos min = new BlockPos(x + dx - w / 2, floor, z + dz - d / 2);
                    BoundingBox box = HousePiece.box(layout, rotation, min).inflatedBy(1);
                    if (builder.findCollisionPiece(box) == null) {
                        builder.addPiece(new VellPiece(layout, true, rotation, min));
                    }
                }
            }
        }
    }
}
