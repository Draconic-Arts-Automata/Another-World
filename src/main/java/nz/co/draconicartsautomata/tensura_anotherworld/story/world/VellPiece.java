package nz.co.draconicartsautomata.tensura_anotherworld.story.world;

import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HouseLayout;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HousePiece;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** One building of Vell. Nobody is at home. */
public class VellPiece extends HousePiece {
    private final boolean founded;

    VellPiece(HouseLayout layout, boolean founded, Rotation rotation, BlockPos min) {
        super(Story.VELL_PIECE.get(), layout, "", "", "", rotation, min);
        this.founded = founded;
    }

    public VellPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Story.VELL_PIECE.get(), tag);
        this.founded = tag.getBoolean("Founded");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super.addAdditionalSaveData(ctx, tag);
        tag.putBoolean("Founded", founded);
    }

    @Override
    protected boolean founded() {
        return founded;
    }

    @Override
    protected void placed(WorldGenLevel level, BlockPos pos, char c, RandomSource random) {
        if (c == 'C') {
            RandomizableContainer.setBlockEntityLootTable(level, random, pos, ResourceKey.create(Registries.LOOT_TABLE, Races.id("chests/vell")));
        }
    }
}
