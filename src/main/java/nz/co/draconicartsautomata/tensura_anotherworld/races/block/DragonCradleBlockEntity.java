package nz.co.draconicartsautomata.tensura_anotherworld.races.block;

import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.TrueDragon;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesBlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonKind;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A cradle at work: its dragon sleeps on it when someone comes near; beaten, it is an egg here for some days, and then comes back. */
public class DragonCradleBlockEntity extends BlockEntity {
    /** How near someone must come. */
    private static final int REACH = 96;
    private final Called dragon = new Called();

    public DragonCradleBlockEntity(BlockPos pos, BlockState state) {
        super(RacesBlocks.CRADLE.get(), pos, state);
    }

    /** Days until the egg breaks, begun ones counted. */
    int daysLeft() {
        return level instanceof ServerLevel server ? (int) Math.ceil(dragon.restLeft(server) / 24000.0) : 0;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DragonCradleBlockEntity cradle) {
        if (!(level instanceof ServerLevel server)) return;
        boolean egg = state.getValue(DragonCradleBlock.EGG);
        DragonKind kind = state.getValue(DragonCradleBlock.DRAGON);
        if (egg && level.getGameTime() % 10 == 0)
            server.sendParticles(kind.mote(), pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 3, 0.7, 0.8, 0.7, 0.05);
        if (level.getGameTime() % 40 != (pos.asLong() & 31)) return;
        if (!server.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, REACH)) return;
        boolean due = cradle.dragon.due(server, pos, RacesConfig.DRAGON_RETURN_DAYS.get() * 24000);
        if (due) cradle.call(server, pos, kind, egg);
        cradle.setChanged();
        boolean now = cradle.dragon.who() == null;
        if (now != egg) level.setBlock(pos, state.setValue(DragonCradleBlock.EGG, now), Block.UPDATE_ALL);
    }

    private void call(ServerLevel level, BlockPos pos, DragonKind kind, boolean hatched) {
        TrueDragon made = RacesEntities.DRAGONS.get(kind).get().create(level);
        if (made == null) return;
        made.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        made.sleepsAt(pos);
        if (!level.addFreshEntity(made)) return;
        dragon.is(level, pos, made.getUUID());
        if (!hatched) return;
        level.playSound(null, pos, kind.voice(), SoundSource.HOSTILE, 8, 0.6F);
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().closerThan(pos, REACH))
                p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.dragon.hatched", made.getDisplayName()).withStyle(ChatFormatting.AQUA));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        dragon.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        dragon.load(tag);
    }
}
