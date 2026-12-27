package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.CaravanRoute;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.CaravanRoute.Spot;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.CaravanKobold;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Kobold caravans on the road between the settlements of the overworld: villages and hamlets someone has been near
 * ({@code tensura_anotherworld:caravan_stops}), the seats of nations and rivals. A caravan is a place on the map that
 * moves on by day, whoever is there to see it; where a player is near it is a trader, guards and pack llamas walking the
 * same way, folded away again when the player leaves. It rests at night, and for a while at every stop, where it takes
 * on new wares.
 */
public final class Caravans extends SavedData {
    private static final TagKey<Structure> STOPS = TagKey.create(Registries.STRUCTURE, Races.id("caravan_stops"));
    /** Marks the pack llamas (their caravan's id), so that none outlives its caravan. */
    private static final String LLAMA = "TensuraCaravan";
    /** How near a player brings a caravan into the world, and how far off it leaves it (blocks). */
    private static final double SHOW = 96, HIDE = 128;
    /** Blocks between the points it walks to, how near a stop counts as there, stops to choose from, most stops kept. */
    private static final int STRIDE = 12, THERE = 24, CHOICE = 4, MOST_STOPS = 1024;
    /** Seconds without getting on before it is taken as stuck. */
    private static final int STUCK = 30;
    private static final int WARES = 8, GUARDS = 2, LLAMAS = 2;

    /** One caravan. */
    private static final class Caravan {
        private final UUID id;
        private Spot at, to;
        private @Nullable Spot from;
        /** Game time until which it rests at the stop it is at. */
        private long rests;
        private int guards;
        // not saved: its wares (it takes on new ones after a restart), and those of it that stand in the world
        private @Nullable MerchantOffers wares;
        private @Nullable CaravanKobold trader;
        private final List<Entity> train = new ArrayList<>();
        private double left = Double.MAX_VALUE;
        private int stuck;
        private boolean greeted;

        private Caravan(UUID id, Spot at, Spot to, int guards) {
            this.id = id;
            this.at = at;
            this.to = to;
            this.guards = guards;
        }
    }

    private final List<Spot> stops = new ArrayList<>();
    private final Map<UUID, Caravan> caravans = new HashMap<>();
    /** The day a caravan last could set out. */
    private long lastDay = -1;

    public static void register(IEventBus gameBus) {
        CaravanGoods.ALL.listen();
        CaravanGoods.SPIRITS.listen();
        gameBus.addListener(Caravans::onChunkLoad);
        gameBus.addListener(Caravans::onLevelTick);
        gameBus.addListener(Caravans::onJoin);
        gameBus.addListener(Caravans::onDrops);
    }

    public static Caravans of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Caravans::new, Caravans::load, null), "kobold_caravans");
    }

    /** A settlement that comes into view is one the caravans know. */
    private static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || event.getChunk().getAllStarts().isEmpty()) return;
        Registry<Structure> structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Map.Entry<Structure, StructureStart> e : event.getChunk().getAllStarts().entrySet()) {
            if (!e.getValue().isValid() || !structures.wrapAsHolder(e.getKey()).is(STOPS)) continue;
            BlockPos p = e.getValue().getBoundingBox().getCenter();
            Spot stop = new Spot(p.getX(), p.getZ());
            level.getServer().execute(() -> of(level.getServer()).know(stop));   // (not while the first chunks of a world still load)
        }
    }

    private void know(Spot stop) {
        if (stops.size() >= MOST_STOPS || stops.stream().anyMatch(s -> s.distance(stop) < 64)) return;
        stops.add(stop);
        setDirty();
    }

    /** Every place a caravan may call at. */
    private List<Spot> stops(ServerLevel level) {
        List<Spot> all = new ArrayList<>(stops);
        NationData nations = NationData.get(level.getServer());
        nations.all().stream().filter(n -> n.dimension == level.dimension()).forEach(n -> all.add(new Spot(n.core.getX(), n.core.getZ())));
        nations.rivals().stream().filter(r -> r.dimension == level.dimension()).forEach(r -> all.add(new Spot(r.seat.getX(), r.seat.getZ())));
        return all;
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && level.getGameTime() % 20 == 0) of(level.getServer()).second(level);
    }

    private void second(ServerLevel level) {
        long day = level.getDayTime() / 24_000;
        if (day != lastDay) {                                                  // a new one sets out, if the roads are short of one
            lastDay = day;
            setDirty();
            List<Spot> known = stops(level);
            if (caravans.size() < CaravanRoute.wanted(known.size(), RacesConfig.CARAVANS.get())) setOut(level, known);
        }
        for (Caravan c : List.copyOf(caravans.values())) {
            if (c.trader != null && c.trader.isRemoved()) fold(c);
            if (c.trader == null) travel(level, c);
            else if (c.trader.isAlive()) walk(level, c);
        }
    }

    private boolean setOut(ServerLevel level, List<Spot> known) {
        if (known.isEmpty()) return false;
        Random random = new Random(level.random.nextLong());
        Spot at = known.get(random.nextInt(known.size()));
        Spot to = CaravanRoute.next(at, null, known, RacesConfig.CARAVAN_RANGE.get(), CHOICE, random);
        if (to == null) return false;
        Caravan c = new Caravan(UUID.randomUUID(), at, to, GUARDS);
        caravans.put(c.id, c);
        setDirty();
        return true;
    }

    // --- out of sight -------------------------------------------------------------------------------------------------

    private void travel(ServerLevel level, Caravan c) {
        if (!CaravanRoute.camps(level.getDayTime()) && level.getGameTime() >= c.rests) {
            c.at = CaravanRoute.step(c.at, c.to, RacesConfig.CARAVAN_SPEED.get());
            setDirty();
            if (c.at.distance(c.to) < 1) arrive(level, c);
        }
        if (nearest(level, c.at, SHOW) != null) show(level, c);
    }

    private static @Nullable ServerPlayer nearest(ServerLevel level, Spot at, double within) {
        ServerPlayer best = null;
        double far = within;
        for (ServerPlayer p : level.players()) {
            double d = Math.hypot(p.getX() - at.x(), p.getZ() - at.z());
            if (p.isSpectator() || d > far) continue;
            best = p;
            far = d;
        }
        return best;
    }

    /** At a stop: it rests, its guards are made up again, it takes on new wares and settles where to go next. */
    private void arrive(ServerLevel level, Caravan c) {
        Spot next = CaravanRoute.next(c.to, c.from, stops(level), RacesConfig.CARAVAN_RANGE.get(), CHOICE, new Random(level.random.nextLong()));
        if (next == null) next = c.from != null ? c.from : c.to;
        c.from = c.to;
        c.to = next;
        c.rests = level.getGameTime() + RacesConfig.CARAVAN_REST.get() * 1200L;
        c.guards = GUARDS;
        c.wares = null;
        c.left = Double.MAX_VALUE;
        c.stuck = 0;
        setDirty();
    }

    // --- in sight -----------------------------------------------------------------------------------------------------

    /** Dry, solid ground in a column that is loaded, or null. */
    private static @Nullable BlockPos ground(ServerLevel level, double x, double z) {
        BlockPos column = BlockPos.containing(x, level.getSeaLevel(), z);
        if (!level.isPositionEntityTicking(column)) return null;
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        return level.getFluidState(top.below()).isEmpty() && level.getBlockState(top.below()).isFaceSturdy(level, top.below(), Direction.UP) ? top : null;
    }

    private void show(ServerLevel level, Caravan c) {
        BlockPos at = ground(level, c.at.x(), c.at.z());
        if (at == null) return;                                                // at sea or in a swamp: it goes on unseen
        CaravanKobold trader = RacesEntities.CARAVAN_KOBOLD.get().create(level);
        if (trader == null) return;
        trader.join(c.id, null);
        place(level, trader, at);
        c.trader = trader;
        c.left = Double.MAX_VALUE;
        c.stuck = 0;
        c.greeted = false;
        for (int i = 0; i < c.guards; i++) {
            CaravanKobold guard = RacesEntities.CARAVAN_KOBOLD.get().create(level);
            if (guard == null) continue;
            guard.join(c.id, trader);
            place(level, guard, beside(level, at));
            c.train.add(guard);
        }
        for (int i = 0; i < LLAMAS; i++) {
            Llama llama = new PackLlama(level);
            llama.getPersistentData().putUUID(LLAMA, c.id);
            llama.setTamed(true);
            llama.setBodyArmorItem(new ItemStack(i == 0 ? Items.ORANGE_CARPET : Items.BROWN_CARPET));
            place(level, llama, beside(level, at));
            llama.setLeashedTo(trader, true);
            c.train.add(llama);
        }
    }

    /**
     * A caravan's llama, a vanilla one to everybody who sees it. It is gone when the caravan leaves, so it takes nothing
     * from anyone (a chest, a rider, a lead), and its own lead and blanket are nobody's to have.
     */
    private static final class PackLlama extends Llama {
        private PackLlama(Level level) {
            super(EntityType.LLAMA, level);
        }

        @Override
        public InteractionResult mobInteract(Player player, InteractionHand hand) {
            return InteractionResult.PASS;
        }

        @Override
        public boolean canBeLeashed() {
            return false;
        }

        @Override
        public void dropLeash(boolean broadcast, boolean drop) {
            super.dropLeash(broadcast, false);
        }

        @Override
        public boolean canChangeDimensions(Level from, Level to) {
            return false;
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }
    }

    private static BlockPos beside(ServerLevel level, BlockPos at) {
        for (int i = 0; i < 6; i++) {
            BlockPos p = ground(level, at.getX() + level.random.nextInt(7) - 3, at.getZ() + level.random.nextInt(7) - 3);
            if (p != null && Math.abs(p.getY() - at.getY()) <= 3) return p;
        }
        return at;
    }

    private static void place(ServerLevel level, Mob mob, BlockPos at) {
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        level.addFreshEntity(mob);
    }

    private void walk(ServerLevel level, Caravan c) {
        CaravanKobold trader = c.trader;
        c.at = new Spot(trader.getX(), trader.getZ());
        setDirty();
        ServerPlayer near = nearest(level, c.at, HIDE);
        if (near == null || !level.isPositionEntityTicking(trader.blockPosition())) {
            fold(c);
            return;
        }
        for (Entity e : c.train) {                                             // one left behind catches up
            if (!e.isAlive()) continue;
            if (e.distanceToSqr(trader) > 24 * 24) e.teleportTo(trader.getX(), trader.getY(), trader.getZ());
            if (e instanceof Llama llama && !llama.isLeashed()) llama.setLeashedTo(trader, true);
        }
        if (!c.greeted && near.distanceToSqr(trader) < 24 * 24) {
            c.greeted = true;
            near.sendSystemMessage(Component.translatable("message.tensura_anotherworld.caravan"));
            level.playSound(null, trader.blockPosition(), SoundEvents.BELL_BLOCK, trader.getSoundSource(), 1, 1.4F);
        }
        if (CaravanRoute.camps(level.getDayTime()) || level.getGameTime() < c.rests || trader.isTrading()) {
            trader.head(null);
            return;
        }
        double left = c.at.distance(c.to);
        if (left < THERE) {
            arrive(level, c);
            trader.head(null);
            return;
        }
        if (left < c.left - 1) {
            c.left = left;
            c.stuck = 0;
        } else if (++c.stuck >= STUCK && nearest(level, c.at, 48) == null) {   // a lake or a cliff in the way, and nobody close: it gets round unseen
            fold(c);
            c.at = CaravanRoute.step(c.at, c.to, STRIDE);
            return;
        }
        Spot ahead = CaravanRoute.step(c.at, c.to, STRIDE);
        BlockPos next = ground(level, ahead.x(), ahead.z());
        double way = Math.atan2(c.to.z() - c.at.z(), c.to.x() - c.at.x());
        for (int turn = 1; next == null && turn <= 4; turn++) {                // water ahead: along it, to one side or the other
            double a = way + (turn % 2 == 0 ? -1 : 1) * Math.PI / 4 * ((turn + 1) / 2);
            next = ground(level, c.at.x() + Math.cos(a) * STRIDE, c.at.z() + Math.sin(a) * STRIDE);
        }
        trader.head(next);
    }

    /** Out of the world again; the caravan goes on from where it was. */
    private static void fold(Caravan c) {
        for (Entity e : c.train) {
            if (e.isRemoved()) continue;
            if (e instanceof Llama llama && llama.isLeashed()) llama.dropLeash(true, false);
            e.discard();
        }
        c.train.clear();
        if (c.trader != null && c.trader.isAlive()) c.trader.discard();
        c.trader = null;
    }

    /** One of its people died: a guard is missed until the next stop, without its trader the caravan is no more. */
    public void fell(CaravanKobold one) {
        Caravan c = caravans.get(one.caravan());
        if (c == null) return;
        if (one.guard()) {
            c.guards = Math.max(0, c.guards - 1);
        } else {
            caravans.remove(c.id);
            fold(c);
        }
        setDirty();
    }

    /** What the caravan has to sell (null if there is no such caravan). */
    public @Nullable MerchantOffers wares(UUID caravan) {
        Caravan c = caravans.get(caravan);
        if (c == null) return null;
        if (c.wares == null) c.wares = CaravanGoods.load(WARES, new Random());
        return c.wares;
    }

    /** A pack llama saved with its chunk belongs to a caravan that has gone on without it. */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.loadedFromDisk() && event.getEntity().getPersistentData().hasUUID(LLAMA)) event.setCanceled(true);
    }

    /** Its blanket is the caravan's, not to be had anew each time it comes by. */
    private static void onDrops(LivingDropsEvent event) {
        if (event.getEntity().getPersistentData().hasUUID(LLAMA))
            event.getDrops().removeIf(d -> d.getItem().is(Items.ORANGE_CARPET) || d.getItem().is(Items.BROWN_CARPET));
    }

    // --- for operators ------------------------------------------------------------------------------------------------

    public List<String> describe() {
        List<String> out = new ArrayList<>();
        out.add(stops.size() + " settlements known, " + caravans.size() + " caravans");
        caravans.values().forEach(c -> out.add(at(c.at) + " -> " + at(c.to) + (c.trader != null ? " (in sight)" : "")));
        return out;
    }

    private static String at(Spot s) {
        return Math.round(s.x()) + " " + Math.round(s.z());
    }

    /** Sends a caravan off now; false if there are no two settlements to go between. */
    public boolean send(ServerLevel level) {
        return setOut(level, stops(level));
    }

    // --- saving -------------------------------------------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag places = new ListTag();
        for (Spot s : stops) places.add(spot(s));
        tag.put("Stops", places);
        ListTag list = new ListTag();
        for (Caravan c : caravans.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", c.id);
            t.put("At", spot(c.at));
            t.put("To", spot(c.to));
            if (c.from != null) t.put("From", spot(c.from));
            t.putLong("Rests", c.rests);
            t.putInt("Guards", c.guards);
            list.add(t);
        }
        tag.put("Caravans", list);
        tag.putLong("Day", lastDay);
        return tag;
    }

    private static Caravans load(CompoundTag tag, HolderLookup.Provider registries) {
        Caravans out = new Caravans();
        for (Tag t : tag.getList("Stops", Tag.TAG_COMPOUND)) out.stops.add(spot((CompoundTag) t));
        for (Tag t : tag.getList("Caravans", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Caravan one = new Caravan(c.getUUID("Id"), spot(c.getCompound("At")), spot(c.getCompound("To")), c.getInt("Guards"));
            if (c.contains("From")) one.from = spot(c.getCompound("From"));
            one.rests = c.getLong("Rests");
            out.caravans.put(one.id, one);
        }
        out.lastDay = tag.getLong("Day");
        return out;
    }

    private static CompoundTag spot(Spot s) {
        CompoundTag t = new CompoundTag();
        t.putDouble("X", s.x());
        t.putDouble("Z", s.z());
        return t;
    }

    private static Spot spot(CompoundTag t) {
        return new Spot(t.getDouble("X"), t.getDouble("Z"));
    }
}
