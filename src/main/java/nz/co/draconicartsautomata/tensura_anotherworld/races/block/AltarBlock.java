package nz.co.draconicartsautomata.tensura_anotherworld.races.block;

import com.mojang.serialization.MapCodec;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.Nullable;

/**
 * An element's altar: a lord altar in the Spirit World (the region's elemental lord comes to whoever approaches), or an
 * elemental shrine in the overworld (elementals of its element gather while people are near). Its element is part of it.
 */
public class AltarBlock extends BaseEntityBlock {
    public static final EnumProperty<Affinity> ELEMENT = EnumProperty.create("element", Affinity.class);
    private final boolean lord;

    public AltarBlock(boolean lord, Properties properties) {
        super(properties);
        this.lord = lord;
        registerDefaultState(stateDefinition.any().setValue(ELEMENT, Affinity.FLAME));
    }

    public boolean lord() {
        return lord;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new AltarBlock(lord, p));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ELEMENT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AltarBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, RacesBlocks.ALTAR.get(), AltarBlockEntity::serverTick);
    }
}
