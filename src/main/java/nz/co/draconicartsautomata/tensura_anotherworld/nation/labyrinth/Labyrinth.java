package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import dev.architectury.event.EventResult;
import io.github.manasmods.tensura.entity.template.subclass.ISubordinate;
import io.github.manasmods.tensura.event.TensuraEntityEvents;
import io.github.manasmods.tensura.event.TensuraSkillEvents;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.nations.Nations;
import nz.co.draconicartsautomata.nations.api.Citizenship;
import nz.co.draconicartsautomata.nations.api.JobWork;
import nz.co.draconicartsautomata.nations.api.VisitorEvent;
import nz.co.draconicartsautomata.nations.api.VisitorHooks;
import nz.co.draconicartsautomata.nations.core.BuildingDef;
import nz.co.draconicartsautomata.nations.core.Job;
import nz.co.draconicartsautomata.nations.core.Skills;
import nz.co.draconicartsautomata.nations.core.VisitorDef;
import nz.co.draconicartsautomata.nations.world.Construction;
import nz.co.draconicartsautomata.nations.world.Jobs;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.nations.world.NationStorage;
import nz.co.draconicartsautomata.nations.world.Visit;
import nz.co.draconicartsautomata.nations.world.Visitors;
import nz.co.draconicartsautomata.tensura_anotherworld.TensuraAnotherWorld;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Climb;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Stretch;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.EventPriority;
import com.mojang.serialization.Codec;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * A nation's labyrinth: a gate in the land ({@link LabyrinthGateBlock}, in a building that provides {@code labyrinth}), and behind it,
 * in a world of its own, floor below floor ({@link Stretch}) for players to go down through ({@link Run}). Nobody dies in there. Its
 * keeper opens more floors from the nation's stores; visiting adventurers go in unseen and pay for it.
 */
public final class Labyrinth {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, id("labyrinth"));
    /** What a building with a gate provides. */
    static final String PROVIDES = "labyrinth";
    /** Floors a new labyrinth has, and what the keeper does for each more. */
    static final int FIRST_FLOORS = 5, WORK = 60;
    /** How long others may go in after somebody, how near one's creatures come along from, how near the gate one is to be, and most runs at once. */
    static final int JOIN_SECONDS = 60, NEAR = 10, MOST = 64;

    public static final DataRegistry<Stretch> STRETCHES = new DataRegistry<>(TensuraAnotherWorld.MOD_ID, "labyrinth", "labyrinth floors", Stretch.CODEC);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TensuraAnotherWorld.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TensuraAnotherWorld.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, TensuraAnotherWorld.MOD_ID);
    public static final DeferredBlock<LabyrinthGateBlock> GATE = BLOCKS.register("labyrinth_gate", () -> new LabyrinthGateBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_PURPLE).strength(5.0F, 1200.0F).requiresCorrectToolForDrops().lightLevel(s -> 11).sound(SoundType.AMETHYST)));
    public static final DeferredItem<?> GATE_ITEM = ITEMS.registerSimpleBlockItem(GATE);
    static final Supplier<AttachmentType<Progress>> PROGRESS = ATTACHMENTS.register("labyrinth",
            () -> AttachmentType.builder(() -> Progress.NEW).serialize(Progress.CODEC).copyOnDeath().build());
    /** What a player is to Ramiris ({@link Hostess}). */
    static final Supplier<AttachmentType<Integer>> RAMIRIS_IS = ATTACHMENTS.register("ramiris",
            () -> AttachmentType.builder(() -> Hostess.STRANGER).serialize(Codec.INT).copyOnDeath().build());
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, TensuraAnotherWorld.MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<Ramiris>> RAMIRIS = ENTITIES.register("ramiris", () ->
            EntityType.Builder.<Ramiris>of(Ramiris::new, MobCategory.MISC).sized(0.4F, 0.7F).fireImmune().clientTrackingRange(8).noSave().build("tensura_anotherworld:ramiris"));
    private static final List<Run> RUNS = new ArrayList<>();

    private Labyrinth() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, path);
    }

    public static void register(IEventBus modBus, IEventBus bus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(RAMIRIS.get(), Ramiris.attributes().build()));
        STRETCHES.listen();
        modBus.addListener(LabyrinthPayloads::register);
        Nations.job(new Job(TensuraAnotherWorld.MOD_ID + ":labyrinth_keeper", Skills.Kind.INTELLECT, Skills.Kind.ENDURANCE, 176, false, null), Jobs.inBuilding(Labyrinth::deepen, null));
        Nations.visitors(new VisitorHooks() {
            @Override
            public boolean comes(ServerLevel level, NationRecord settlement, VisitorDef def) {
                return !def.visits().contains(PROVIDES) || opened(level.getServer(), settlement);      // who comes for a labyrinth comes where there is one
            }
        });
        bus.addListener((VisitorEvent e) -> {
            if (e.change() == VisitorEvent.Change.LEFT) visited(e.visit());
        });
        bus.addListener((ServerStartedEvent e) -> Hostess.moveIn(e.getServer()));
        bus.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 100 == 7) Hostess.look(e.getServer());
            if (e.getServer().getTickCount() % 20 != 3) return;
            for (Run r : List.copyOf(RUNS)) r.second();
            RUNS.removeIf(Run::empty);
        });
        inside(bus);
    }

    static MutableComponent say(String key, Object... args) {
        return Component.translatable("message.tensura_anotherworld.labyrinth." + key, args);
    }

    static long day(MinecraftServer server) {
        return server.overworld().getDayTime() / 24_000;
    }

    static ItemStack stack(Stretch.Amount a) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(a.item())).map(i -> new ItemStack(i, a.count())).orElse(ItemStack.EMPTY);
    }

    /** What a floor is like; empty: labyrinths don't go so deep. */
    static Optional<Stretch> stretch(int floor) {
        return STRETCHES.all().values().stream().filter(s -> s.from() <= floor && floor <= s.to()).findFirst();
    }

    /** Whether a creature's order is to come along. */
    static boolean follows(Mob mob) {
        return !Citizenship.get().isWandering(mob) && !(mob instanceof ISubordinate s && s.isOrderedToSit()) && !(mob instanceof TamableAnimal t && t.isOrderedToSit());
    }

    // ---- the gate ----------------------------------------------------------------------------------------------------

    /** Whether a nation's gate leads somewhere: it is built, and Ramiris is there. */
    private static boolean opened(MinecraftServer server, NationRecord nation) {
        return built(nation) && Labyrinths.of(server).of(nation.owner).ramiris;
    }

    static boolean built(NationRecord nation) {
        for (NationRecord.Built b : nation.built) {
            BuildingDef def = Construction.def(b.building());
            if (def != null && def.provides().getOrDefault(PROVIDES, 0) > 0) return true;
        }
        return false;
    }

    /** The nation whose labyrinth a gate leads to: the one whose land it stands on, if it has built one. */
    private static Optional<NationRecord> at(ServerPlayer player, BlockPos gate) {
        ServerLevel level = player.serverLevel();
        if (!gate.closerToCenterThan(player.position(), NEAR) || !level.getBlockState(gate).is(GATE.get())) return Optional.empty();
        return NationData.get(level.getServer()).all().stream().filter(n -> n.dimension == level.dimension() && n.inTerritory(gate) && built(n)).findFirst();
    }

    private static Optional<Run> of(UUID who) {
        return RUNS.stream().filter(r -> r.has(who)).findFirst();
    }

    static void use(ServerPlayer player, BlockPos pos, LabyrinthGateBlock.Way way) {
        if (way != LabyrinthGateBlock.Way.IN) {
            of(player.getUUID()).ifPresent(r -> {
                if (way == LabyrinthGateBlock.Way.OUT) r.leaves(player);
                else r.down(player, pos);
            });
            return;
        }
        NationRecord nation = at(player, pos).orElse(null);
        if (nation == null) {
            player.displayClientMessage(say("shut"), true);
            return;
        }
        Labyrinths.House house = Labyrinths.of(player.server).of(nation.owner);
        if (!house.ramiris) {
            player.sendSystemMessage(say("no_ramiris"));
            return;
        }
        int passed = player.getData(PROGRESS).of(nation.owner, day(player.server)).passed();
        Component next = stretch(house.floors + 1).<Component>map(s -> house.work > 0 ? say("digging", house.floors + 1, house.work * 100 / WORK) : say("next", house.floors + 1, amounts(s.deepen())))
                .orElseGet(() -> say("deepest"));
        PacketDistributor.sendToPlayer(player, new LabyrinthPayloads.Open(pos, nation.name(), house.floors, passed, next,
                Climb.starts(passed, house.floors), RUNS.stream().filter(r -> r.owner.equals(nation.owner)).flatMap(r -> r.party().stream()).toList(), house.board, house.magicules));
    }

    private static Component amounts(List<Stretch.Amount> what) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < what.size(); i++) {
            if (i > 0) out.append(", ");
            out.append(what.get(i).count() + " ").append(stack(what.get(i)).getHoverName());
        }
        return out;
    }

    /** Whether a player may go in now; says why not. */
    private static boolean ready(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || of(player.getUUID()).isPresent()) return false;
        if (player.level().getDifficulty() == Difficulty.PEACEFUL) {
            player.displayClientMessage(say("peaceful"), true);
            return false;
        }
        return true;
    }

    static void enter(ServerPlayer player, BlockPos gate, int floor) {
        NationRecord nation = at(player, gate).orElse(null);
        ServerLevel level = player.server.getLevel(LEVEL);
        if (nation == null || level == null || !opened(player.server, nation) || !ready(player)) return;
        int passed = player.getData(PROGRESS).of(nation.owner, day(player.server)).passed();
        if (!Climb.starts(passed, Labyrinths.of(player.server).of(nation.owner).floors).contains(floor)) return;
        int slot = 0;
        while (taken(slot)) slot++;
        Run run = new Run(level, nation.owner, nation.name(), GlobalPos.of(player.level().dimension(), gate), slot, floor);
        if (slot < MOST && run.joins(player)) RUNS.add(run);
        else player.displayClientMessage(say("shut"), true);
    }

    private static boolean taken(int slot) {
        return RUNS.stream().anyMatch(r -> r.slot == slot);
    }

    static void join(ServerPlayer player, BlockPos gate, UUID id) {
        NationRecord nation = at(player, gate).orElse(null);
        if (nation == null || !ready(player)) return;
        Run run = RUNS.stream().filter(r -> r.id.equals(id) && r.owner.equals(nation.owner)).findFirst().orElse(null);
        if (run == null || run.party().isEmpty()) {
            player.displayClientMessage(say("gone_on"), true);
            return;
        }
        int passed = player.getData(PROGRESS).of(nation.owner, day(player.server)).passed();
        if (run.first - 1 > passed) player.displayClientMessage(say("not_yet", run.first - 1), true);
        else run.joins(player);
    }

    // ---- the nation's side -------------------------------------------------------------------------------------------

    /** One action of the keeper: work at the next floor, once what it costs was in the stores. */
    private static boolean deepen(JobWork.Context ctx) {
        ServerLevel level = ctx.level();
        Labyrinths all = Labyrinths.of(level.getServer());
        Labyrinths.House house = all.of(ctx.nation().owner);
        Stretch s = stretch(house.floors + 1).orElse(null);
        if (s == null || !house.ramiris) return false;
        if (house.work == 0) {
            List<ItemStack> cost = s.deepen().stream().map(Labyrinth::stack).filter(i -> !i.isEmpty()).toList();
            for (ItemStack c : cost) if (NationStorage.countLocal(level, ctx.nation(), c.getItem()) < c.getCount()) return false;
            for (ItemStack c : cost) NationStorage.take(level, ctx.nation(), c.getItem(), c.getCount());
        }
        if (++house.work >= WORK) {
            house.work = 0;
            house.floors++;
            ServerPlayer leader = level.getServer().getPlayerList().getPlayer(ctx.nation().owner);
            if (leader != null) leader.sendSystemMessage(say("opened", house.floors, ctx.nation().name()));
        }
        all.setDirty();
        return true;
    }

    /** A visitor who saw the labyrinth goes home: an adventurer went in, and pays for how far they came. */
    private static void visited(Visit v) {
        if (!v.guest().seen.contains(PROVIDES) || !v.def().kind().equals(VisitorDef.ADVENTURER)) return;
        Labyrinths all = Labyrinths.of(v.level().getServer());
        Labyrinths.House house = all.of(v.nation().owner);
        Random random = new Random(v.level().getRandom().nextLong());
        int passed = Climb.visitor(random, house.floors);
        house.enter(new Labyrinths.Entry(v.guest().id, v.visitor().getDisplayName().getString(), passed, Climb.points(random, passed)));
        all.setDirty();
        stretch(passed).ifPresent(s -> NationStorage.deliver(v.level(), v.nation(), s.fee().stream().map(Labyrinth::stack).filter(i -> !i.isEmpty()).toList(), v.nation().core));
        Visitors.renown(v.level(), v.nation(), passed == house.floors ? 1 : 0.25);
    }

    // ---- inside ------------------------------------------------------------------------------------------------------

    private static boolean in(Level level) {
        return level != null && !level.isClientSide() && level.dimension() == LEVEL;
    }

    private static boolean builder(Entity e) {
        return e instanceof Player p && p.isCreative();
    }

    private static EventResult stop(boolean yes) {
        return yes ? EventResult.interruptFalse() : EventResult.pass();
    }

    private static boolean climbs(Entity e) {
        return e != null && in(e.level()) && of(e.getUUID()).isPresent();
    }

    /** What holds in the labyrinth: it can't be broken, nobody dies for good, nothing lasting is taken. */
    private static void inside(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, (LivingDeathEvent e) -> {
            LivingEntity who = e.getEntity();
            if (!in(who.level()) || e.getSource().is(DamageTypes.GENERIC_KILL)) return;
            Run run = of(who.getUUID()).orElse(null);
            if (run == null) return;
            e.setCanceled(true);
            run.falls(who);
        });
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent e) -> {
            if (in(e.getEntity().level())) for (Run r : RUNS) r.slain(e.getEntity().getUUID(), e.getSource().getEntity());
        });
        bus.addListener((EntityLeaveLevelEvent e) -> {
            Entity.RemovalReason why = e.getEntity().getRemovalReason();
            if (in(e.getLevel()) && why != null && why.shouldDestroy()) for (Run r : RUNS) r.removed(e.getEntity().getUUID());
        });
        bus.addListener((EntityJoinLevelEvent e) -> {                            // what a run that is over left behind
            Entity who = e.getEntity();
            if (!in(e.getLevel()) || !e.loadedFromDisk() || who instanceof Player || of(who.getUUID()).isPresent() || RUNS.stream().anyMatch(r -> r.monster(who.getUUID()))) return;
            if (!(who instanceof LivingEntity l) || Tracking.owner(l) == null) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, (BlockEvent.BreakEvent e) -> {
            if (in(e.getPlayer().level()) && !builder(e.getPlayer())) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, (BlockEvent.EntityPlaceEvent e) -> {
            if (e.getEntity() != null && in(e.getEntity().level()) && !builder(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickItem e) -> {
            if (!in(e.getLevel()) || !(e.getItemStack().getItem() instanceof BucketItem) || builder(e.getEntity())) return;
            e.setCancellationResult(InteractionResult.FAIL);
            e.setCanceled(true);
        });
        bus.addListener((ExplosionEvent.Detonate e) -> {
            if (in(e.getLevel())) e.getAffectedBlocks().clear();
        });
        bus.addListener((EntityMobGriefingEvent e) -> {
            if (e.getEntity() != null && in(e.getEntity().level())) e.setCanGrief(false);
        });
        TensuraSkillEvents.SKILL_GRIEF_PRE.register((skill, level, user, x, y, z) -> stop(user != null && in(user.level())));
        TensuraEntityEvents.POSSESSION_EVENT.register((by, body) -> stop(climbs(body) || body instanceof Ramiris));
        TensuraEntityEvents.ENERGY_DRAIN_EVENT.register((drained, by, type, gain, amount, share) -> stop(climbs(drained) && switch (type.get()) {
            case MAX_AURA, MAX_MAGICULE, MAX_EP -> true;
            default -> false;
        }));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> of(e.getEntity().getUUID()).ifPresent(r -> r.gone(e.getEntity().getUUID(), null)));
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {                 // went offline inside: out they come
            if (!(e.getEntity() instanceof ServerPlayer p) || p.getData(PROGRESS).home().isEmpty()) return;
            p.server.execute(() -> {
                GlobalPos home = p.getData(PROGRESS).home().orElse(null);
                if (home == null || p.hasDisconnected() || of(p.getUUID()).isPresent()) return;
                p.setData(PROGRESS, p.getData(PROGRESS).from(Optional.empty()));
                if (p.level().dimension() != LEVEL) return;
                ServerLevel to = p.server.getLevel(home.dimension());
                BlockPos at = to == null ? p.server.overworld().getSharedSpawnPos() : home.pos();
                p.teleportTo(to == null ? p.server.overworld() : to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getYRot(), p.getXRot());
            });
        });
        bus.addListener((ServerStoppingEvent e) -> {
            RUNS.forEach(Run::stop);
            RUNS.clear();
        });
        bus.addListener((ServerStoppedEvent e) -> RUNS.clear());
    }
}
