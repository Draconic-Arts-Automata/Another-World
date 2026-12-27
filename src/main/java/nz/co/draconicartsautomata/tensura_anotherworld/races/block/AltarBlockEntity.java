package nz.co.draconicartsautomata.tensura_anotherworld.races.block;

import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.ElementalEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Elements;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesBlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * An altar at work. Its element is the land's, settled the first time it ticks (however it was placed). A lord altar
 * calls its region's lord when someone comes within reach and none is about; once its lord falls, the next comes after
 * a few days. A shrine keeps a few elementals of its element about while people are near.
 */
public class AltarBlockEntity extends BlockEntity {
    /** Ticks a fallen lord's altar rests (three days), how near someone must come, how many elementals a shrine keeps. */
    public static final int LORD_REST = 3 * 24000, REACH = 24, SHRINE_KEEPS = 3;
    private final Called lord = new Called();
    private boolean settled;

    public AltarBlockEntity(BlockPos pos, BlockState state) {
        super(RacesBlocks.ALTAR.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AltarBlockEntity altar) {
        if (!(level instanceof ServerLevel server)) return;
        if (!altar.settled) {
            altar.settled = true;
            altar.setChanged();
            Affinity land = Elements.byLand(level.getBiome(pos), pos, level);
            if (state.getValue(AltarBlock.ELEMENT) != land) {
                state = state.setValue(AltarBlock.ELEMENT, land);
                level.setBlock(pos, state, Block.UPDATE_ALL);
            }
        }
        if (level.getGameTime() % 100 != (pos.asLong() & 63)) return;
        if (!server.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, REACH)) return;
        Affinity element = state.getValue(AltarBlock.ELEMENT);
        if (state.getBlock() instanceof AltarBlock block && block.lord()) altar.callLord(server, pos, element);
        else altar.gather(server, pos, element);
    }

    private void callLord(ServerLevel level, BlockPos pos, Affinity element) {
        if (!lord.due(level, pos, LORD_REST)) {
            setChanged();
            return;
        }
        lord.is(level, pos, summon(level, pos, RacesEntities.ELEMENTAL_LORD.get(), element, 4));
        setChanged();
    }

    private void gather(ServerLevel level, BlockPos pos, Affinity element) {
        if (level.getRandom().nextInt(6) != 0) return;
        int near = level.getEntitiesOfClass(ElementalEntity.class, new AABB(pos).inflate(16), e -> e.affinity() == element).size();
        if (near < SHRINE_KEEPS) summon(level, pos, RacesEntities.ELEMENTAL.get(), element, level.getRandom().nextFloat() < 0.8F ? 1 : 2);
    }

    @Nullable
    private static UUID summon(ServerLevel level, BlockPos pos, EntityType<? extends ElementalEntity> type, Affinity element, int stage) {
        ElementalEntity e = type.create(level);
        if (e == null) return null;
        e.moveTo(pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        e.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
        e.become(element, stage);
        level.addFreshEntity(e);
        return e.getUUID();
    }

    /** For tests: the lord this altar called, if any. */
    @Nullable
    public UUID lord() {
        return lord.who();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        lord.save(tag);
        tag.putBoolean("Settled", settled);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        lord.load(tag);
        settled = tag.getBoolean("Settled");
    }
}
