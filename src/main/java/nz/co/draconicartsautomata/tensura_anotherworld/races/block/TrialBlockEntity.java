package nz.co.draconicartsautomata.tensura_anotherworld.races.block;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.TrialWaves;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.ElementalEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.ElementalLord;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesBlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * An element trial at work: three waves of its element's spirits, and once the last has fallen, a core of the element.
 * Then it rests for three days. A wave not beaten in five minutes ends it. A trial under way is not kept when it is
 * unloaded: it can be begun again.
 */
public class TrialBlockEntity extends BlockEntity {
    public static final int REST = 3 * 24000, REST_LOST = 1200, WAVE_TIME = 5 * 60 * 20, RANGE = 24;
    private final Set<UUID> spirits = new HashSet<>();
    private int wave;
    private long restUntil, waveEnds;

    public TrialBlockEntity(BlockPos pos, BlockState state) {
        super(RacesBlocks.TRIAL.get(), pos, state);
    }

    /** Begins, if it is not under way or resting; {@code by} is told, if a player began it. */
    void begin(ServerLevel level, @Nullable ServerPlayer by) {
        if (wave > 0) return;
        long rest = restUntil - level.getGameTime();
        if (rest > 0) {
            if (by != null) by.displayClientMessage(Component.translatable("message.tensura_anotherworld.trial.rests", (rest + 1199) / 1200), true);
            return;
        }
        call(level, 1);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TrialBlockEntity trial) {
        if (trial.wave == 0 || level.getGameTime() % 10 != 0 || !(level instanceof ServerLevel server)) return;
        if (server.getDifficulty() == Difficulty.PEACEFUL) {                     // the spirits vanish by themselves: nobody beat them
            trial.lost(server);
            return;
        }
        trial.spirits.removeIf(id -> !(server.getEntity(id) instanceof ElementalEntity e && e.isAlive()));
        if (trial.spirits.isEmpty()) {
            if (trial.wave < TrialWaves.WAVES) trial.call(server, trial.wave + 1);
            else trial.won(server);
        } else if (level.getGameTime() > trial.waveEnds) {
            trial.lost(server);
        } else {
            for (UUID id : trial.spirits) {
                if (server.getEntity(id) instanceof ElementalEntity e && e.getTarget() == null)
                    e.setTarget(server.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, RANGE, true));
            }
        }
    }

    private Affinity element() {
        return getBlockState().getValue(AltarBlock.ELEMENT);
    }

    private List<ServerPlayer> near(ServerLevel level) {
        return level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(worldPosition.getCenter()) < RANGE * RANGE);
    }

    private void call(ServerLevel level, int number) {
        wave = number;
        waveEnds = level.getGameTime() + WAVE_TIME;
        spirits.clear();
        List<ServerPlayer> players = near(level);
        TrialWaves w = TrialWaves.of(number, (int) players.stream().filter(p -> !p.isCreative()).count());
        for (int i = 0; i < w.count(); i++) {
            ElementalEntity e = RacesEntities.ELEMENTAL.get().create(level);
            if (e == null) continue;
            double angle = Math.PI * 2 * i / w.count();
            e.become(element(), w.stage(i));
            e.moveTo(worldPosition.getX() + 0.5 + Math.cos(angle) * 4.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5 + Math.sin(angle) * 4.5,
                    level.getRandom().nextFloat() * 360, 0);
            e.setPersistenceRequired();
            e.restrictTo(worldPosition, RANGE);
            level.addFreshEntity(e);
            level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 1, e.getZ(), 15, 0.3, 0.6, 0.3, 0.05);
            spirits.add(e.getUUID());
        }
        level.playSound(null, worldPosition, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.5F, 0.6F + 0.2F * number);
        tell(players, Component.translatable("message.tensura_anotherworld.trial.wave", number, TrialWaves.WAVES));
    }

    private void won(ServerLevel level) {
        end(level, REST);
        tell(near(level), Component.translatable("message.tensura_anotherworld.trial.won"));
        near(level).forEach(p -> Milestones.award(p, "spirit/trial"));
        give(level, new ItemStack(ElementalLord.core(element())));
        give(level, new ItemStack(RacesItems.SPIRIT_STONE.get(), 4 + level.getRandom().nextInt(5)));
        level.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1, 1);
    }

    private void lost(ServerLevel level) {
        for (UUID id : spirits) if (level.getEntity(id) instanceof ElementalEntity e) e.discard();
        end(level, REST_LOST);
        tell(near(level), Component.translatable("message.tensura_anotherworld.trial.lost"));
    }

    private void end(ServerLevel level, int rest) {
        wave = 0;
        spirits.clear();
        restUntil = level.getGameTime() + rest;
        setChanged();
    }

    private void give(ServerLevel level, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5, stack, 0, 0.15, 0);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    private static void tell(List<ServerPlayer> players, Component text) {
        for (Player p : players) p.displayClientMessage(text, true);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("RestUntil", restUntil);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        restUntil = tag.getLong("RestUntil");
    }
}
