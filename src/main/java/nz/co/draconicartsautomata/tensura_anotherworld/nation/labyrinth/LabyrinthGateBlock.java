package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** The gate of a nation's labyrinth, and inside it the way out and the way down of each floor. */
public class LabyrinthGateBlock extends Block {
    public enum Way implements StringRepresentable {
        IN("in"), OUT("out"), DOWN("down");

        private final String id;

        Way(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public static final EnumProperty<Way> WAY = EnumProperty.create("way", Way.class);

    public LabyrinthGateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(WAY, Way.IN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WAY);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) Labyrinth.use(p, pos, state.getValue(WAY));
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
