package nz.co.draconicartsautomata.tensura_anotherworld.races.world.gen;

import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.block.DragonCradleBlock;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LairShape;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesBlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** The whole of the lair, block by block from its shape. */
public class LairPiece extends StructurePiece {

    /** What a lair is built of: four stones for the floor and three for the wall, the commonest first; the nest's two and its glass. */
    private record Stones(Block[] floor, Block[] wall, Block scar, Block tip, Block nest, Block oldNest, Block glass, Block stair) {
        static Stones of(DragonKind dragon) {
            return switch (dragon) {
                case STORM -> new Stones(new Block[]{Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.SMOOTH_BASALT, Blocks.TUFF}, new Block[]{Blocks.SMOOTH_BASALT, Blocks.DEEPSLATE, Blocks.TUFF},
                        Blocks.WAXED_OXIDIZED_CUT_COPPER, Blocks.LIGHTNING_ROD, Blocks.WAXED_OXIDIZED_COPPER, Blocks.WAXED_WEATHERED_COPPER, Blocks.TINTED_GLASS, Blocks.COBBLED_DEEPSLATE_STAIRS);
                case FROST -> new Stones(new Block[]{Blocks.SNOW_BLOCK, Blocks.CALCITE, Blocks.DIORITE, Blocks.SNOW_BLOCK}, new Block[]{Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.CALCITE},
                        Blocks.LIGHT_BLUE_TERRACOTTA, Blocks.BLUE_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.DIORITE_STAIRS);
                case FLAME -> new Stones(new Block[]{Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS},
                        new Block[]{Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.MAGMA_BLOCK}, Blocks.GILDED_BLACKSTONE, Blocks.MAGMA_BLOCK, Blocks.POLISHED_BLACKSTONE, Blocks.GILDED_BLACKSTONE,
                        Blocks.ORANGE_STAINED_GLASS, Blocks.BLACKSTONE_STAIRS);
                case STAR -> new Stones(new Block[]{Blocks.END_STONE_BRICKS, Blocks.END_STONE_BRICKS, Blocks.END_STONE, Blocks.PURPUR_BLOCK}, new Block[]{Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.PURPUR_BLOCK},
                        Blocks.AMETHYST_BLOCK, Blocks.END_ROD, Blocks.PURPUR_BLOCK, Blocks.CRYING_OBSIDIAN, Blocks.PURPLE_STAINED_GLASS, Blocks.END_STONE_BRICK_STAIRS);
            };
        }
    }

    private final DragonKind dragon;
    private final Stones stones;
    private final BlockPos middle;
    private final long seed;
    private final LairShape shape;

    LairPiece(BlockPos middle, long seed, DragonKind dragon) {
        super(SpiritPlaces.LAIR_PIECE.get(), 0, new BoundingBox(middle.getX() - LairShape.OUT, middle.getY() - LairShape.DEEP, middle.getZ() - LairShape.OUT,
                middle.getX() + LairShape.OUT, middle.getY() + LairShape.HIGH, middle.getZ() + LairShape.OUT));
        this.middle = middle;
        this.seed = seed;
        this.dragon = dragon;
        this.stones = Stones.of(dragon);
        this.shape = new LairShape(seed, dragon.lair());
    }

    public LairPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(SpiritPlaces.LAIR_PIECE.get(), tag);
        middle = BlockPos.of(tag.getLong("Middle"));
        seed = tag.getLong("Seed");
        dragon = tag.contains("Dragon") ? DragonKind.valueOf(tag.getString("Dragon")) : DragonKind.STORM;    // the first had no name in it
        stones = Stones.of(dragon);
        shape = new LairShape(seed, dragon.lair());
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("Middle", middle.asLong());
        tag.putLong("Seed", seed);
        tag.putString("Dragon", dragon.name());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBox, ChunkPos chunk,
                            BlockPos pivot) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(chunkBox.minX(), boundingBox.minX()); x <= Math.min(chunkBox.maxX(), boundingBox.maxX()); x++) {
            for (int z = Math.max(chunkBox.minZ(), boundingBox.minZ()); z <= Math.min(chunkBox.maxZ(), boundingBox.maxZ()); z++) {
                for (int y = LairShape.HIGH; y >= -LairShape.DEEP; y--) {
                    LairShape.Part part = shape.at(x - middle.getX(), y, z - middle.getZ());
                    if (part == LairShape.Part.NONE) continue;
                    pos.set(x, middle.getY() + y, z);
                    if (level.isOutsideBuildHeight(pos)) continue;
                    if (part == LairShape.Part.AIR && y < 0 && !level.getFluidState(pos).isEmpty()) continue;             // a way down into the sea
                    if (part == LairShape.Part.BASE && solid(level.getBlockState(pos))) break;                 // down to the ground
                    place(level, pos.immutable(), part, random);
                }
            }
        }
    }

    private static boolean solid(BlockState state) {
        return !state.isAir() && !state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    private void place(WorldGenLevel level, BlockPos pos, LairShape.Part part, RandomSource random) {
        level.setBlock(pos, switch (part) {
            case AIR -> Blocks.AIR.defaultBlockState();
            case SCAR -> stones.scar.defaultBlockState();
            case ROD -> stones.tip.defaultBlockState();
            case NEST -> (shape.noise(pos.getX(), pos.getZ(), pos.getY()) < 0.3 ? stones.oldNest : stones.nest).defaultBlockState();
            case GLASS -> stones.glass.defaultBlockState();
            case CHEST -> Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pos.getX() < middle.getX() ? Direction.SOUTH : Direction.NORTH);
            case CRADLE -> RacesBlocks.DRAGON_CRADLE.get().defaultBlockState().setValue(DragonCradleBlock.DRAGON, dragon);
            case STEP_EAST -> step(Direction.WEST);
            case STEP_SOUTH -> step(Direction.NORTH);
            case STEP_WEST -> step(Direction.EAST);
            case STEP_NORTH -> step(Direction.SOUTH);
            default -> stone(pos, part);
        }, Block.UPDATE_CLIENTS);
        if (part == LairShape.Part.CHEST) RandomizableContainer.setBlockEntityLootTable(level, random, pos,
                ResourceKey.create(Registries.LOOT_TABLE, Races.id("chests/" + dragon.getSerializedName() + "_lair")));
    }

    /** A step going up toward {@code to}. */
    private BlockState step(Direction to) {
        return stones.stair.defaultBlockState().setValue(StairBlock.FACING, to);
    }

    /** Its stones, mixed. */
    private BlockState stone(BlockPos pos, LairShape.Part part) {
        double n = shape.noise(pos.getX() + pos.getY() * 57, pos.getZ(), 2);
        if (part == LairShape.Part.WALL_STONE) return stones.wall[n < 0.4 ? 0 : n < 0.75 ? 1 : 2].defaultBlockState();
        return stones.floor[n < 0.45 ? 0 : n < 0.7 ? 1 : n < 0.9 ? 2 : 3].defaultBlockState();
    }
}
