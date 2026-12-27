package nz.co.draconicartsautomata.tensura_anotherworld.nation.guild;

import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.core.GuildTask;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.AdventurersGuild.card;
import static nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.AdventurersGuild.say;

/**
 * Tasks done at a place out there. A nest: its creatures are there once the player comes near, and all have to go. An
 * escort: somebody waits, walks with the player to the guild's board, and is set upon twice on the way. A compass, given
 * with the task and gone with it, shows the way.
 */
final class Trips {
    /** Whose task a creature is part of, and which: on the creature, and (the task only) on the compass. */
    private static final String FOR = "TensuraGuildFor", TASK = "TensuraGuildTask";
    /** How far out: at rank F, more for each rank above, and by chance. */
    private static final int NEAREST = 160, RANK = 40, CHANCE = 80;
    /** How near a player brings it to life, how near who is escorted follows from, and how near the board is there. */
    private static final int COMES = 48, FOLLOWS = 24, ARRIVES = 10;
    private static final int AMBUSHES = 2;

    private Trips() {
    }

    static void register(IEventBus bus) {
        bus.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer p && (p.tickCount + p.getId()) % 20 == 0 && p.isAlive() && !p.isSpectator()) second(p);
        });
        bus.addListener(Trips::onJoin);
    }

    /** One left behind in land nobody was at when its task ended goes when that land is seen again. */
    private static void onJoin(EntityJoinLevelEvent event) {
        CompoundTag tag = event.getEntity().getPersistentData();
        if (!event.loadedFromDisk() || !tag.hasUUID(FOR) || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof LivingEntity e)) return;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(tag.getUUID(FOR));
        if (player != null && card(player).held(tag.getString(TASK)).isEmpty() && Tracking.owner(e) == null) event.setCanceled(true);
    }

    /** Picks a place for a task: on dry land, as far as the land can be told without seeing it. */
    static Card.Trip plan(ServerLevel level, BlockPos board, GuildTask t) {
        RandomSource random = level.random;
        BlockPos at = board;
        for (int i = 0; i < 24; i++) {
            double way = random.nextDouble() * Math.PI * 2, far = NEAREST + RANK * t.rank().ordinal() + random.nextInt(CHANCE);
            at = BlockPos.containing(board.getX() + Math.cos(way) * far, level.getSeaLevel(), board.getZ() + Math.sin(way) * far);
            Holder<Biome> biome = level.getNoiseBiome(at.getX() >> 2, at.getY() >> 2, at.getZ() >> 2);
            if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER) && level.getWorldBorder().isWithinBounds(at)) break;
        }
        return new Card.Trip(level.dimension(), at, board, List.of(), false, (int) flat(at, board), 0);
    }

    private static double flat(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /** What the board says of a player's own task: where it is. */
    static Optional<Component> hint(ServerPlayer player, GuildTask t, Card.Held h) {
        return h.trip().map(trip -> trip.walking() ? say("hint.walking")
                : say("hint." + t.task().kind() + "_at", trip.place().getX(), trip.place().getZ()));
    }

    // ---- the compass -------------------------------------------------------------------------------------------------

    static void compass(ServerPlayer player, GuildTask t, Card.Held h) {
        if (h.trip().isEmpty()) return;
        ItemStack compass = new ItemStack(Items.COMPASS);
        CompoundTag mark = new CompoundTag();
        mark.putString(TASK, h.key());
        compass.set(DataComponents.CUSTOM_DATA, CustomData.of(mark));
        compass.set(DataComponents.ITEM_NAME, say("compass", AdventurersGuild.name(t)));
        point(compass, h.trip().get(), false);
        player.getInventory().placeItemBackInInventory(compass);
    }

    /** Shows the way there, or home again. */
    private static void point(ItemStack compass, Card.Trip trip, boolean home) {
        LodestoneTracker to = new LodestoneTracker(Optional.of(GlobalPos.of(trip.dimension(), home ? trip.home() : trip.place())), false);
        if (!to.equals(compass.get(DataComponents.LODESTONE_TRACKER))) compass.set(DataComponents.LODESTONE_TRACKER, to);
    }

    private static List<ItemStack> compasses(ServerPlayer player, String key) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(Items.COMPASS) && s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(TASK).equals(key)) out.add(s);
        }
        return out;
    }

    /** A task is paid, lost or given up: its compass goes, and whoever is still about for it. */
    static void over(ServerPlayer player, Card.Held h) {
        compasses(player, h.key()).forEach(s -> s.setCount(0));
        h.trip().ifPresent(trip -> {
            ServerLevel level = player.server.getLevel(trip.dimension());
            if (level != null) for (UUID id : trip.there()) if (level.getEntity(id) instanceof Mob m) leave(level, m);
        });
    }

    /** They go, unless somebody won them over meanwhile. */
    private static void leave(ServerLevel level, Mob mob) {
        if (Tracking.owner(mob) != null) return;
        level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + 1, mob.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        mob.discard();
    }

    // ---- being there -------------------------------------------------------------------------------------------------

    private static void second(ServerPlayer player) {
        for (Card.Held h : card(player).tasks()) {
            GuildTask t = AdventurersGuild.TASKS.get(h.task()).orElse(null);
            Card.Trip trip = h.trip().orElse(null);
            if (t == null || trip == null || trip.dimension() != player.level().dimension()) continue;
            if (h.progress() >= t.task().count()) {
                compasses(player, h.key()).forEach(s -> point(s, trip, true));
                continue;
            }
            Card.Trip now = t.clear() ? nest(player, h, t, trip) : escort(player, h, t, trip);
            if (now == null) continue;
            if (!now.equals(trip)) player.setData(AdventurersGuild.CARD, card(player).change(h.key(), x -> x.with(now)));
            compasses(player, h.key()).forEach(s -> point(s, now, now.walking()));
        }
    }

    /** Whether the player is so near, and the place so much there, that who belongs to it would be seen. */
    private static boolean near(ServerPlayer player, BlockPos place, int within) {
        return flat(player.blockPosition(), place) < within && player.serverLevel().isPositionEntityTicking(place)
                && player.serverLevel().areEntitiesLoaded(ChunkPos.asLong(place));
    }

    private static List<UUID> alive(ServerLevel level, List<UUID> ids) {
        return ids.stream().filter(id -> level.getEntity(id) instanceof LivingEntity e && e.isAlive() && Tracking.owner(e) == null).toList();
    }

    /** Its creatures come out when the player does; those that got lost come again. */
    private static Card.Trip nest(ServerPlayer player, Card.Held h, GuildTask t, Card.Trip trip) {
        ServerLevel level = player.serverLevel();
        if (!near(player, trip.place(), trip.there().isEmpty() ? COMES : FOLLOWS) || level.getDifficulty() == Difficulty.PEACEFUL) return trip;
        if (!alive(level, trip.there()).isEmpty()) return trip;
        BlockPos middle = ground(level, trip.place(), 24, level.random);
        List<UUID> there = new ArrayList<>();
        for (int i = h.progress(); i < t.task().count(); i++) {
            Mob one = put(level, t.task().target(), ground(level, middle, 9, level.random), player, h);
            if (one == null) continue;
            glow(one);
            there.add(one.getUUID());
        }
        if (!there.isEmpty()) player.sendSystemMessage(say("nest", AdventurersGuild.name(t)));
        return trip.at(middle).with(there);
    }

    private static void glow(Mob mob) {
        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION, 0, false, false));
    }

    /** Null: it is over. */
    private static @Nullable Card.Trip escort(ServerPlayer player, Card.Held h, GuildTask t, Card.Trip trip) {
        ServerLevel level = player.serverLevel();
        if (trip.there().isEmpty() || !(level.getEntity(trip.there().get(0)) instanceof Mob who) || !who.isAlive()) {
            if (!near(player, trip.place(), trip.there().isEmpty() ? COMES : ARRIVES)) return trip;
            BlockPos at = ground(level, trip.place(), 24, level.random);
            Mob one = put(level, t.task().target(), at, player, h);
            if (one == null) return trip;
            glow(one);
            return trip.at(at).with(List.of(one.getUUID()));
        }
        BlockPos at = who.blockPosition();
        double away = who.distanceTo(player);
        if (!trip.walking()) {
            if (away > 8) {                                                      // not one to stroll off while they wait
                walk(who, trip.place());
                return trip;
            }
            player.sendSystemMessage(say("escort", who.getDisplayName()));
            trip = trip.walks();
        }
        walk(who, away < FOLLOWS ? player.blockPosition() : at);
        if (flat(at, trip.home()) < ARRIVES) {
            player.sendSystemMessage(say("arrived", who.getDisplayName()));
            level.playSound(null, at, SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.6F, 1.4F);
            leave(level, who);
            AdventurersGuild.progress(player, h, t);
            Card.Trip there = trip.at(trip.home()).with(List.of());
            player.setData(AdventurersGuild.CARD, card(player).change(h.key(), x -> x.with(there)));
            return null;
        }
        if (t.foes() > 0 && trip.ambushes() < AMBUSHES && away < FOLLOWS && level.getDifficulty() != Difficulty.PEACEFUL
                && flat(at, trip.home()) < trip.far() * (1 - (trip.ambushes() + 1.0) / (AMBUSHES + 1))) {
            ambush(player, t, who);
            trip = trip.ambushed();
        }
        return flat(at, trip.place()) > 4 ? trip.at(at) : trip;
    }

    private static void walk(Mob who, BlockPos to) {
        if (who instanceof PersonEntity p) {
            if (!p.inRoutine()) p.joinRoutine(to);
            p.goTo(to, 3);
        } else if (!to.closerThan(who.blockPosition(), 3)) {
            who.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 1.1);
        }
    }

    private static void ambush(ServerPlayer player, GuildTask t, Mob who) {
        ServerLevel level = player.serverLevel();
        double way = level.random.nextDouble() * Math.PI * 2;
        BlockPos from = who.blockPosition().offset((int) (Math.cos(way) * 14), 0, (int) (Math.sin(way) * 14));
        for (int i = 0; i < t.foes(); i++) {
            Mob foe = put(level, t.foe(), ground(level, from, 4, level.random), null, null);
            if (foe != null) foe.setTarget(i % 2 == 0 ? who : player);
        }
        player.sendSystemMessage(say("ambush"));
        level.playSound(null, from, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 16, 1.2F);
    }

    /** Puts a creature there; one that is part of a task ({@code h}) is marked and stays. */
    private static @Nullable Mob put(ServerLevel level, String type, BlockPos at, @Nullable ServerPlayer player, @Nullable Card.Held h) {
        EntityType<?> kind = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(type)).orElse(null);
        if (kind == null || !(kind.create(level) instanceof Mob mob)) return null;
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        if (player != null && h != null) {
            mob.getPersistentData().putUUID(FOR, player.getUUID());
            mob.getPersistentData().putString(TASK, h.key());
            mob.setPersistenceRequired();
        }
        return level.addFreshEntity(mob) ? mob : null;
    }

    /** Dry, solid ground within {@code r} of a place (its own surface, where there is none). */
    private static BlockPos ground(ServerLevel level, BlockPos near, int r, RandomSource random) {
        for (int i = 0; i < 40; i++) {
            BlockPos column = i == 0 && r > 16 ? near : near.offset(random.nextInt(2 * r + 1) - r, 0, random.nextInt(2 * r + 1) - r);
            if (!level.isPositionEntityTicking(column)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (level.getFluidState(top.below()).isEmpty() && level.getBlockState(top.below()).isFaceSturdy(level, top.below(), Direction.UP)) return top;
        }
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, near);
    }

    /** Somebody who was part of a task died; false if it was nobody's. */
    static boolean fell(ServerLevel level, LivingEntity dead) {
        if (!dead.getPersistentData().hasUUID(FOR)) return false;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(dead.getPersistentData().getUUID(FOR));
        Card.Held h = player == null ? null : card(player).held(dead.getPersistentData().getString(TASK)).orElse(null);
        GuildTask t = h == null ? null : AdventurersGuild.TASKS.get(h.task()).orElse(null);
        if (t == null || h.progress() >= t.task().count()) return true;
        if (t.clear()) {
            AdventurersGuild.progress(player, h, t);
            return true;
        }
        player.setData(AdventurersGuild.CARD, card(player).without(h.key()));
        over(player, h);
        AdventurersGuild.gone(level.getServer(), h.key());
        player.sendSystemMessage(say("lost", dead.getDisplayName()));
        return true;
    }
}
