package nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen;

import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.people.People;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.Hamlets;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * One building of a hamlet, turned by {@code rotation} (its door, drawn on the south side, then faces the middle),
 * standing on the ground at the box's floor - with its household, who are placed with it (one of them following
 * {@code profession}, if there is one).
 */
public class HousePiece extends StructurePiece {
    private final HouseLayout layout;
    private final String race, household, profession;
    private final Rotation rotation;

    HousePiece(HouseLayout layout, String race, String household, String profession, Rotation rotation, BlockPos min) {
        this(People.HOUSE_PIECE.get(), layout, race, household, profession, rotation, min);
    }

    protected HousePiece(StructurePieceType type, HouseLayout layout, String race, String household, String profession, Rotation rotation, BlockPos min) {
        super(type, 0, box(layout, rotation, min));
        this.layout = layout;
        this.race = race;
        this.household = household;
        this.profession = profession;
        this.rotation = rotation;
    }

    public HousePiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        this(People.HOUSE_PIECE.get(), tag);
    }

    protected HousePiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
        layout = HouseLayout.CODEC.parse(NbtOps.INSTANCE, tag.get("Layout")).getOrThrow();
        race = tag.getString("Race");
        household = tag.getString("Household");
        profession = tag.getString("Profession");
        rotation = Rotation.valueOf(tag.getString("Rotation"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.put("Layout", HouseLayout.CODEC.encodeStart(NbtOps.INSTANCE, layout).getOrThrow());
        tag.putString("Race", race);
        tag.putString("Household", household);
        tag.putString("Profession", profession);
        tag.putString("Rotation", rotation.name());
    }

    /** The box a layout takes, turned, from its north-west floor corner. */
    public static BoundingBox box(HouseLayout layout, Rotation rotation, BlockPos min) {
        boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        int w = turned ? layout.depth() : layout.width(), d = turned ? layout.width() : layout.depth();
        return new BoundingBox(min.getX(), min.getY(), min.getZ(), min.getX() + w - 1, min.getY() + layout.height() - 1, min.getZ() + d - 1);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBox,
                            ChunkPos chunk, BlockPos pivot) {
        for (int y = 0; y < layout.height(); y++) {
            for (int z = 0; z < layout.depth(); z++) {
                for (int x = 0; x < layout.width(); x++) {
                    char c = layout.at(x, y, z);
                    BlockState state = layout.block(c);
                    if (state == null) continue;
                    BlockPos pos = world(x, y, z);
                    if (!chunkBox.isInside(pos)) continue;
                    state = state.rotate(level, pos, rotation);
                    level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                    Block b = state.getBlock();
                    if (b instanceof FenceBlock || b instanceof IronBarsBlock || b instanceof WallBlock || b instanceof StairBlock)
                        level.getChunk(pos).markPosForPostprocessing(pos);           // connects once the chunk is done
                    if (y == 0 && !state.isAir() && founded()) foundation(level, pos.below(), state);
                    placed(level, pos, c, random);
                }
            }
        }
    }

    /** What stands at a character's place besides its block: here, the people. */
    protected void placed(WorldGenLevel level, BlockPos pos, char c, RandomSource random) {
        if (c == 'S' || c == 's') settle(level, pos, c == 's');
    }

    /** Whether its floor goes down to the ground. */
    protected boolean founded() {
        return true;
    }

    /** The floor goes down to the ground (on a slope, or over a dip). */
    private static void foundation(WorldGenLevel level, BlockPos pos, BlockState floor) {
        for (int i = 0; i < 12 && pos.getY() > level.getMinBuildHeight(); i++, pos = pos.below()) {
            BlockState here = level.getBlockState(pos);
            if (!here.isAir() && !here.canBeReplaced() && here.getFluidState().isEmpty()) return;
            level.setBlock(pos, floor, Block.UPDATE_CLIENTS);
        }
    }

    /** One of the household, placed and marked; they become someone on their first tick ({@link Hamlets}). */
    private void settle(WorldGenLevel level, BlockPos pos, boolean child) {
        PersonEntity p = nz.co.draconicartsautomata.nations.people.People.PERSON.get().create(level.getLevel());
        if (p == null) return;
        p.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        p.setPersistenceRequired();
        Hamlets.mark(p, race, household, child, profession);
        level.addFreshEntityWithPassengers(p);
    }

    /** A layout position (x west to east, z north to south, before turning) in the world. */
    private BlockPos world(int x, int y, int z) {
        int w = layout.width(), d = layout.depth();
        int rx, rz;
        switch (rotation) {
            case CLOCKWISE_90 -> { rx = d - 1 - z; rz = x; }
            case CLOCKWISE_180 -> { rx = w - 1 - x; rz = d - 1 - z; }
            case COUNTERCLOCKWISE_90 -> { rx = z; rz = w - 1 - x; }
            default -> { rx = x; rz = z; }
        }
        return new BlockPos(boundingBox.minX() + rx, boundingBox.minY() + y, boundingBox.minZ() + rz);
    }
}
