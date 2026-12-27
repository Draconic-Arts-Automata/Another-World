package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Birth;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Climb;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Maze;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Stretch;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Some players on their way through a labyrinth together, each with their creatures. The floors are theirs alone, raised as the first
 * of them comes there and emptied once the last has gone on. Not kept when the server stops: everybody is put out then.
 */
final class Run {
    /** Blocks between the runs, and between the floors of one. */
    private static final int APART = 128, Y = 32;
    /** Magicules at the gate above which its labyrinth is fuller than by itself. */
    static final double FULLER_FROM = 15_000;
    /** How dense they are on the first floor at most, and with every floor down: the deeper, the stronger what forms. */
    private static final double FIRST_DENSITY = 15_000, DEEPER = 2_000;
    /** The most monsters on a floor and in all of a run's; seconds between two that form anew, and how far from everybody. */
    private static final int FULLEST = 60, ALL = 120, AGAIN = 15, AWAY = 10;
    private static final ResourceLocation FIT = ResourceLocation.fromNamespaceAndPath("tensura_anotherworld", "labyrinth_fit");

    private static final class Member {
        final String name;
        final GlobalPos home;
        final Set<UUID> creatures = new HashSet<>();
        int floor, passed, score;
        long since;

        Member(String name, GlobalPos home) {
            this.name = name;
            this.home = home;
        }
    }

    private static final class Floor {
        final int number;
        final Stretch stretch;
        final Maze maze;
        final BlockPos corner;
        final Set<UUID> monsters = new HashSet<>(), guardians = new HashSet<>();
        final long built;
        /** Those that formed later: no points for them, or one could stay for ever. */
        final Set<UUID> formed = new HashSet<>();
        /** How many magicules keep it at. */
        int full;

        Floor(int number, Stretch stretch, Maze maze, BlockPos corner, long built) {
            this.number = number;
            this.stretch = stretch;
            this.maze = maze;
            this.corner = corner;
            this.built = built;
        }

        AABB box() {
            return new AABB(corner.getX(), corner.getY(), corner.getZ(), corner.getX() + maze.size(), corner.getY() + Maze.HIGH + 1, corner.getZ() + maze.size());
        }

        BlockPos arrival() {
            return corner.offset(maze.x(0), 1, maze.z(0));
        }
    }

    final UUID id = UUID.randomUUID(), owner;
    final String nation;
    final GlobalPos gate;
    final int slot, first;
    final long begun;
    private final ServerLevel level;
    private final Map<UUID, Member> members = new LinkedHashMap<>();
    private final Map<Integer, Floor> floors = new HashMap<>();

    Run(ServerLevel level, UUID owner, String nation, GlobalPos gate, int slot, int first) {
        this.level = level;
        this.owner = owner;
        this.nation = nation;
        this.gate = gate;
        this.slot = slot;
        this.first = first;
        this.begun = level.getGameTime();
    }

    // ---- who is in it ------------------------------------------------------------------------------------------------

    boolean empty() {
        return members.isEmpty();
    }

    /** Whether this player, or this creature of one of them, is under way here. */
    boolean has(UUID who) {
        if (members.containsKey(who)) return true;
        for (Member m : members.values()) if (m.creatures.contains(who)) return true;
        return false;
    }

    /** Whether this lives here. */
    boolean monster(UUID who) {
        for (Floor f : floors.values()) if (f.monsters.contains(who)) return true;
        return false;
    }

    /** Whom others may still go in after: nobody has gone on yet. */
    Optional<LabyrinthPayloads.Party> party() {
        long left = Labyrinth.JOIN_SECONDS - (level.getGameTime() - begun) / 20;
        if (left <= 0 || members.isEmpty() || members.values().stream().anyMatch(m -> m.floor != first)) return Optional.empty();
        return Optional.of(new LabyrinthPayloads.Party(id, members.values().iterator().next().name, first, (int) left));
    }

    // ---- in, down and out --------------------------------------------------------------------------------------------

    /** A player comes in, with their creatures near them. */
    boolean joins(ServerPlayer player) {
        GlobalPos home = GlobalPos.of(player.level().dimension(), player.blockPosition());
        Member m = new Member(player.getGameProfile().getName(), home);
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(Labyrinth.NEAR),
                e -> e.isAlive() && player.getUUID().equals(Tracking.owner(e)) && Labyrinth.follows(e))) m.creatures.add(mob.getUUID());
        members.put(player.getUUID(), m);
        if (!goesTo(player, m, first)) {
            members.remove(player.getUUID());
            return false;
        }
        player.setData(Labyrinth.PROGRESS, player.getData(Labyrinth.PROGRESS).from(Optional.of(home)));
        Milestones.award(player, "labyrinth/enter");
        return true;
    }

    private boolean goesTo(ServerPlayer player, Member m, int number) {
        Floor f = floors.get(number);
        long day = Labyrinth.day(level.getServer());
        Progress.In done = player.getData(Labyrinth.PROGRESS).of(owner, day);
        if (f == null) {
            f = raise(number, !done.opened(number)).orElse(null);
            if (f == null) return false;
            floors.put(number, f);
        }
        player.setData(Labyrinth.PROGRESS, player.getData(Labyrinth.PROGRESS).with(owner, done.open(number)));
        ServerLevel from = player.serverLevel();
        List<Entity> creatures = m.creatures.stream().map(from::getEntity).filter(e -> e != null && e.isAlive()).toList();
        BlockPos at = f.arrival();
        m.floor = number;
        m.since = level.getGameTime();
        send(player, level, at);
        for (Entity e : creatures) send(e, level, at);
        level.playSound(null, at, SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.25F, 1.4F);
        player.displayClientMessage(Labyrinth.say(Climb.guarded(number) ? "guarded" : "floor", number), true);
        clearUp();
        return true;
    }

    private static void send(Entity e, ServerLevel to, BlockPos at) {
        e.stopRiding();
        e.ejectPassengers();
        e.resetFallDistance();
        e.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), e.getYRot(), e.getXRot());
    }

    /** Used the way down of the floor they are on. */
    void down(ServerPlayer player, BlockPos pos) {
        Member m = members.get(player.getUUID());
        Floor f = m == null ? null : floors.get(m.floor);
        if (f == null || !f.box().contains(pos.getCenter())) return;
        if (!f.guardians.isEmpty()) {
            player.displayClientMessage(Labyrinth.say("guardian_stands"), true);
            return;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            player.displayClientMessage(Labyrinth.say("peaceful"), true);
            return;
        }
        m.score += Climb.points(f.number, (level.getGameTime() - m.since) / 20);
        m.passed = f.number;
        Progress.In done = player.getData(Labyrinth.PROGRESS).of(owner, Labyrinth.day(level.getServer()));
        if (Climb.guarded(f.number)) {
            Milestones.award(player, "labyrinth/floor_" + f.number);
            if (!done.prized(f.number)) for (Stretch.Amount a : f.stretch.prize()) player.getInventory().placeItemBackInInventory(Labyrinth.stack(a));
        }
        player.setData(Labyrinth.PROGRESS, player.getData(Labyrinth.PROGRESS).with(owner, done.pass(f.number)));
        if (f.number >= Labyrinths.of(level.getServer()).of(owner).floors || !goesTo(player, m, f.number + 1)) out(player, "end");
    }

    /** Used the way out. */
    void leaves(ServerPlayer player) {
        if (members.containsKey(player.getUUID())) out(player, "left");
    }

    /** Fell: a player is put out, whole again; one of their creatures goes ahead home. */
    void falls(LivingEntity e) {
        e.setHealth(e.getMaxHealth());
        e.clearFire();
        for (MobEffectInstance x : List.copyOf(e.getActiveEffects())) if (x.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) e.removeEffect(x.getEffect());
        TensuraBridge.wholeSpirit(e);
        if (e instanceof ServerPlayer p) {
            out(p, "fell");
            return;
        }
        for (Member m : members.values()) if (m.creatures.remove(e.getUUID())) home(e, m.home);
    }

    /** Takes a player out, back to the gate, with their creatures. */
    private void out(ServerPlayer player, String how) {
        Member m = members.get(player.getUUID());
        player.sendSystemMessage(Labyrinth.say(how, m.floor, nation));
        gone(player.getUUID(), player);
        home(player, m.home);
        player.setData(Labyrinth.PROGRESS, player.getData(Labyrinth.PROGRESS).from(Optional.empty()));
    }

    /** One of them is under way no longer: what they did is written down, and their creatures go home. */
    void gone(UUID who, @Nullable ServerPlayer player) {
        Member m = members.remove(who);
        if (m == null) return;
        for (UUID id : m.creatures) if (level.getEntity(id) instanceof LivingEntity e) home(e, m.home);
        if (m.passed > 0) {
            Labyrinths all = Labyrinths.of(level.getServer());
            int place = all.of(owner).enter(new Labyrinths.Entry(who, m.name, m.passed, m.score));
            all.setDirty();
            if (player != null) player.sendSystemMessage(place > 0 ? Labyrinth.say("score_board", m.passed, m.score, place) : Labyrinth.say("score", m.passed, m.score));
        }
        clearUp();
    }

    private void home(Entity e, GlobalPos where) {
        ServerLevel to = level.getServer().getLevel(where.dimension());
        send(e, to == null ? level.getServer().overworld() : to, to == null ? level.getServer().overworld().getSharedSpawnPos() : where.pos());
    }

    /** The server stops: creatures go home; the players are put out when they come back. */
    void stop() {
        for (UUID who : List.copyOf(members.keySet())) gone(who, null);
    }

    // ---- as it goes on -----------------------------------------------------------------------------------------------

    void second() {
        for (UUID who : List.copyOf(members.keySet())) {
            Member m = members.get(who);
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(who);
            if (player == null || !player.isAlive()) continue;
            if (player.level() != level) {                                       // by a way of their own
                gone(who, player);
                player.setData(Labyrinth.PROGRESS, player.getData(Labyrinth.PROGRESS).from(Optional.empty()));
                continue;
            }
            Floor f = floors.get(m.floor);
            if (f == null) continue;
            again(f);
            if (!f.box().contains(player.position())) send(player, level, f.arrival());
            for (UUID id : List.copyOf(f.monsters)) {                            // won over: theirs now
                if (!(level.getEntity(id) instanceof LivingEntity e) || !who.equals(Tracking.owner(e))) continue;
                f.monsters.remove(id);
                f.guardians.remove(id);
                m.creatures.add(id);
            }
        }
    }

    /** A creature is no more, killed by {@code by} or whoever that belongs to. */
    void slain(UUID who, @Nullable Entity by) {
        UUID killer = by instanceof Player ? by.getUUID() : by instanceof LivingEntity e ? Tracking.owner(e) : null;
        Member m = killer == null ? null : members.get(killer);
        if (m != null && monster(who) && floors.values().stream().noneMatch(f -> f.formed.contains(who))) m.score += Climb.MONSTER;
    }

    void removed(UUID who) {
        for (Floor f : floors.values()) {
            f.monsters.remove(who);
            f.formed.remove(who);
            if (!f.guardians.remove(who) || !f.guardians.isEmpty()) continue;
            for (ServerPlayer p : level.getPlayers(p -> f.box().contains(p.position()))) {
                p.displayClientMessage(Labyrinth.say("guardian_fell"), true);
                p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7F, 1.2F);
            }
        }
        for (Member m : members.values()) m.creatures.remove(who);
    }

    /** How dense the magicules are that seep down to a floor from the gate. */
    private double seeps(int floor) {
        return Math.min(Labyrinths.of(level.getServer()).of(owner).magicules, FIRST_DENSITY + DEEPER * floor);
    }

    /** What a floor's magicules bring forth: a low monster, whatever else lives there. */
    private Optional<String> born(int floor, Random draw) {
        return Birth.pick(Magicules.BIRTHS.all().values(), seeps(floor), draw).map(Birth::entity);
    }

    /** Where magicules are dense, monsters form anew in place of the slain ones, somewhere nobody is. */
    private void again(Floor f) {
        if ((level.getGameTime() - f.built) / 20 % AGAIN != 0 || Climb.guarded(f.number) || f.monsters.size() >= f.full || level.getDifficulty() == Difficulty.PEACEFUL
                || seeps(f.number) < FULLER_FROM || floors.values().stream().mapToInt(o -> o.monsters.size()).sum() >= ALL) return;
        Random draw = new Random(level.getRandom().nextLong());
        for (int i = 0; i < 2 && f.monsters.size() < f.full; i++) born(f.number, draw).ifPresent(kind -> {
            List<Integer> lairs = f.maze.lairs(width(kind)).stream().filter(room -> level.getNearestPlayer(f.corner.getX() + f.maze.x(room) + 0.5,
                    f.corner.getY() + 1, f.corner.getZ() + f.maze.z(room) + 0.5, AWAY, false) == null).toList();
            if (lairs.isEmpty()) return;
            int room = lairs.get(draw.nextInt(lairs.size()));
            Mob one = put(kind, f.corner.offset(f.maze.x(room), 1, f.maze.z(room)), false);
            if (one == null) return;
            f.monsters.add(one.getUUID());
            f.formed.add(one.getUUID());
            level.sendParticles(ParticleTypes.WITCH, one.getX(), one.getY() + 0.5, one.getZ(), 30, 0.4, 0.5, 0.4, 0.1);
        });
    }

    private static float width(String kind) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(kind)).map(EntityType::getWidth).orElse(1F);
    }

    /** Floors nobody is on are emptied. */
    private void clearUp() {
        for (Floor f : List.copyOf(floors.values())) {
            if (members.values().stream().anyMatch(m -> m.floor == f.number)) continue;
            floors.remove(f.number);
            for (UUID id : f.monsters) if (level.getEntity(id) instanceof Mob e) e.discard();
        }
    }

    // ---- raising a floor ---------------------------------------------------------------------------------------------

    private Optional<Floor> raise(int number, boolean chests) {
        Stretch s = Labyrinth.stretch(number).orElse(null);
        if (s == null) return Optional.empty();
        RandomSource random = level.getRandom();
        Maze maze = new Maze(s.rooms(), Climb.guarded(number), s.chests(), random.nextLong());
        BlockPos corner = new BlockPos(slot * APART, Y, number * APART);
        Floor f = new Floor(number, s, maze, corner, level.getGameTime());
        BlockState floor = block(s.floor(), Blocks.STONE_BRICKS), wall = block(s.wall(), Blocks.STONE_BRICKS), roof = block(s.roof(), Blocks.STONE_BRICKS), lamp = block(s.lamp(), Blocks.GLOWSTONE);
        BlockState gate = Labyrinth.GATE.get().defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(maze.size() - 1, Maze.HIGH, maze.size() - 1))) {
            Maze.Part part = maze.at(pos.getX() - corner.getX(), pos.getY() - corner.getY(), pos.getZ() - corner.getZ());
            level.setBlock(pos, switch (part) {
                case FLOOR -> floor;
                case WALL -> wall;
                case ROOF -> roof;
                case LAMP -> lamp;
                case AIR -> Blocks.AIR.defaultBlockState();
                case OUT -> gate.setValue(LabyrinthGateBlock.WAY, LabyrinthGateBlock.Way.OUT);
                case DOWN -> gate.setValue(LabyrinthGateBlock.WAY, LabyrinthGateBlock.Way.DOWN);
                case CHEST -> chests ? Blocks.CHEST.defaultBlockState() : Blocks.AIR.defaultBlockState();
            }, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (part == Maze.Part.CHEST && chests && level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
                chest.clearContent();                                            // one of an earlier floor may have stood just here
                chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(s.loot())), random.nextLong());
            }
        }
        for (Entity e : level.getEntities((Entity) null, f.box(), e -> !(e instanceof Player) && !has(e.getUUID()))) e.discard();      // what an earlier floor here left
        Random draw = new Random(random.nextLong());
        if (Climb.guarded(number)) {
            for (int i = 0; i < s.guardian().weight(); i++) {
                Mob g = put(s.guardian().entity(), corner.offset(maze.x(maze.guardian(i)), 1, maze.z(maze.guardian(i))), true);
                if (g == null) continue;
                f.guardians.add(g.getUUID());
                f.monsters.add(g.getUUID());
            }
        }
        int count = s.monsters(number, members.size());
        // its own, and on top of them what the magicules of whoever lives above the gate bring forth
        f.full = Math.min(FULLEST, (int) Math.round(count * Birth.fuller(Labyrinths.of(level.getServer()).of(owner).magicules, FULLER_FROM)));
        int own = Climb.guarded(number) ? count / 2 : count;
        for (int i = 0; i < (Climb.guarded(number) ? own : Math.max(own, f.full)); i++) {
            String kind = i < own ? s.monster(draw) : born(number, draw).orElseGet(() -> s.monster(draw));
            List<Integer> lairs = maze.lairs(width(kind));
            int room = lairs.get(draw.nextInt(lairs.size()));
            Mob one = put(kind, corner.offset(maze.x(room) + (draw.nextBoolean() ? 1 : -1), 1, maze.z(room) + draw.nextInt(3) - 1), false);
            if (one != null) f.monsters.add(one.getUUID());
        }
        return Optional.of(f);
    }

    private static BlockState block(String id, Block otherwise) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.tryParse(id)).orElse(otherwise).defaultBlockState();
    }

    private @Nullable Mob put(String type, BlockPos at, boolean guardian) {
        EntityType<?> kind = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(type)).orElse(null);
        if (kind == null || !(kind.create(level) instanceof Mob mob)) return null;
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        mob.setPersistenceRequired();
        if (!level.addFreshEntity(mob)) return null;
        mob.refreshDimensions();                                                 // its kind and its rank may have made it larger by now
        double fit = Maze.fit(mob.getBbWidth(), mob.getBbHeight(), guardian);
        AttributeInstance scale = mob.getAttribute(Attributes.SCALE);
        if (fit < 1 && scale != null) {
            scale.addOrReplacePermanentModifier(new AttributeModifier(FIT, fit - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            mob.refreshDimensions();
        }
        return mob;
    }
}
