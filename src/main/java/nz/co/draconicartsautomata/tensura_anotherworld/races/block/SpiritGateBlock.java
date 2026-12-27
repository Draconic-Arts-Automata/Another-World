package nz.co.draconicartsautomata.tensura_anotherworld.races.block;

import nz.co.draconicartsautomata.tensura_anotherworld.races.world.SpiritWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The gate of the Dwelling of the Elementals (and each way back): used, it takes a spiritual body across. */
public class SpiritGateBlock extends Block {
    public SpiritGateBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer sp && SpiritWorld.travel(sp) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }
}
