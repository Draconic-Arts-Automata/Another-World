package nz.co.draconicartsautomata.tensura_anotherworld.races.block;

import com.mojang.serialization.MapCodec;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesBlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonKind;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonLairs;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Where a True Dragon sleeps, and where its egg lies once it was beaten ({@link DragonCradleBlockEntity}). */
public class DragonCradleBlock extends BaseEntityBlock {
    public static final BooleanProperty EGG = BooleanProperty.create("egg");
    /** Whose cradle it is. */
    public static final EnumProperty<DragonKind> DRAGON = EnumProperty.create("dragon", DragonKind.class);
    private static final VoxelShape BOWL = Block.box(0, 0, 0, 16, 6, 16), WITH_EGG = Block.box(0, 0, 0, 16, 16, 16);

    public DragonCradleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(EGG, false).setValue(DRAGON, DragonKind.STORM));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(DragonCradleBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(EGG, DRAGON);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(EGG) ? WITH_EGG : BOWL;
    }

    /** Touched, the egg tells when it breaks, and those who beat its dragon where another sleeps. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(EGG)) return InteractionResult.PASS;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof DragonCradleBlockEntity cradle) {
            player.displayClientMessage(Component.translatable("message.tensura_anotherworld.dragon.egg", cradle.daysLeft()), true);
            if (player instanceof ServerPlayer p && Milestones.has(p, "dragon/" + state.getValue(DRAGON).getSerializedName() + "_beaten")) DragonLairs.tell(p);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DragonCradleBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, RacesBlocks.CRADLE.get(), DragonCradleBlockEntity::serverTick);
    }
}
