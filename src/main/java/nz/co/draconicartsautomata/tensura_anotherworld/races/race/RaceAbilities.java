package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.data.TensuraRaceTags;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.Optional;
import java.util.function.Predicate;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.InsectSoldier;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesBlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** What our races' ability key does, and the race traits that act on their own. */
public final class RaceAbilities {
    /** Insectar blows against daemons. */
    public static final float DAEMON_BANE = 1.5F;
    private static final String SUMMONED_AT = "tensura_anotherworld:summoned_at", FLYING = "tensura_anotherworld:race_flight";
    /** Seconds between a queen's broods, and how long a brood lives. */
    private static final int BROOD_COOLDOWN = 30 * 20, BROOD_LIFE = 180 * 20;

    private RaceAbilities() {
    }

    static void activate(Spec.Ability ability, int stage, ManasRaceInstance instance, LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || player.isSpectator()) return;
        switch (ability) {
            case FLIGHT -> toggleFlight(player);
            case SUMMON_INSECTS -> brood(player, instance);
            case NONE -> { }
            default -> KeyPowers.use(ability, stage, instance, player);
        }
    }

    private static void toggleFlight(ServerPlayer player) {
        if (player.isCreative()) return;
        if (player.getAbilities().mayfly) {
            if (RaceUtils.canStillFly(player, true, true, false)) return;           // something else keeps them flying
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            player.getPersistentData().remove(FLYING);
        } else {
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.getPersistentData().putBoolean(FLYING, true);
        }
        player.onUpdateAbilities();
        player.level().playSound(null, player.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    /** Flight this key gave ends with the race that had it (an elemental that took a tree for its body, a rebirth). */
    private static void groundUnwinged(ServerPlayer player, Optional<ManasRaceInstance> race) {
        if (!player.getPersistentData().contains(FLYING)
                || race.isPresent() && race.get().getRace() instanceof LineRace line && line.spec().ability == Spec.Ability.FLIGHT) return;
        player.getPersistentData().remove(FLYING);
        if (!player.getAbilities().mayfly || RaceUtils.canStillFly(player, true, true, true)) return;
        player.getAbilities().mayfly = false;
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
        player.resetFallDistance();
    }

    /** How many soldiers a queen raises at once: more the stronger she is. */
    public static int broodSize(LivingEntity queen) {
        return (int) Math.min(8, 2 + EnergyHelper.getBaseMaxEP(queen) / 150000);
    }

    /** A queen raises a brood of insect soldiers that fight for her a while. */
    public static int brood(ServerPlayer queen, ManasRaceInstance instance) {
        ServerLevel level = queen.serverLevel();
        long now = level.getGameTime(), last = instance.getOrCreateTag().getLong(SUMMONED_AT);
        if (last != 0 && now - last < BROOD_COOLDOWN) {
            queen.displayClientMessage(Component.translatable("message.tensura_anotherworld.brood_resting", (BROOD_COOLDOWN - (now - last)) / 20), true);
            return 0;
        }
        int n = broodSize(queen), made = 0;
        for (int i = 0; i < n; i++) {
            InsectSoldier soldier = RacesEntities.INSECT_SOLDIER.get().create(level);
            if (soldier == null) continue;
            double a = i * Math.PI * 2 / n;
            soldier.moveTo(queen.getX() + Math.cos(a) * 2, queen.getY(), queen.getZ() + Math.sin(a) * 2, queen.getYRot(), 0);
            soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(soldier.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            soldier.serve(queen, BROOD_LIFE);
            if (level.addFreshEntity(soldier)) made++;
        }
        instance.getOrCreateTag().putLong(SUMMONED_AT, now);
        instance.markDirty();
        RaceAPI.getRaceFrom(queen).markDirty();
        level.playSound(null, queen.blockPosition(), SoundEvents.BEEHIVE_EXIT, SoundSource.PLAYERS, 1.0F, 0.7F);
        return made;
    }

    public static boolean isDaemon(LivingEntity target) {
        if (target.getType().is(TensuraEntityTags.DAEMONS)) return true;
        return RaceAPI.getRaceFrom(target).getRace().map(r -> r.is(TensuraRaceTags.DAEMON)).orElse(false);
    }

    /** Each second: a dryad near Dryas wood (its grove) heals and gathers strength; elementals settle their element. */
    public static void second(ServerPlayer player) {
        Elements.tick(player);
        Optional<ManasRaceInstance> race = RaceAPI.getRaceFrom(player).getRace();
        groundUnwinged(player, race);
        if (race.isPresent() && race.get().getRace() instanceof LineRace line && line.grove() && inGrove(player)) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 0, true, false, true));
        }
    }

    public static boolean inGrove(Player player) {
        BlockPos at = player.blockPosition();
        Level level = player.level();
        Predicate<BlockState> log = s -> s.is(RacesBlocks.DRYAS_LOG.get());
        BlockPos a = at.offset(-6, -3, -6), b = at.offset(6, 6, 6);
        // section by section: one whose palette has no Dryas log is passed over whole
        for (int sx = a.getX() >> 4; sx <= b.getX() >> 4; sx++) for (int sz = a.getZ() >> 4; sz <= b.getZ() >> 4; sz++) {
            ChunkAccess chunk = level.getChunk(sx, sz);
            for (int sy = Math.max(a.getY() >> 4, level.getMinSection()); sy <= Math.min(b.getY() >> 4, level.getMaxSection() - 1); sy++) {
                LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
                if (section.hasOnlyAir() || !section.maybeHas(log)) continue;
                for (int x = Math.max(a.getX(), sx << 4); x <= Math.min(b.getX(), (sx << 4) + 15); x++)
                    for (int y = Math.max(a.getY(), sy << 4); y <= Math.min(b.getY(), (sy << 4) + 15); y++)
                        for (int z = Math.max(a.getZ(), sz << 4); z <= Math.min(b.getZ(), (sz << 4) + 15); z++)
                            if (log.test(section.getBlockState(x & 15, y & 15, z & 15))) return true;
            }
        }
        return false;
    }
}
