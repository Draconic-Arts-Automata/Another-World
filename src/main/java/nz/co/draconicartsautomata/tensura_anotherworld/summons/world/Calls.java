package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.tensura.data.TensuraRaceTags;
import io.github.manasmods.tensura.entity.magic.field.beam.SummoningBeam;
import io.github.manasmods.tensura.registry.dimension.TensuraDimensions;
import io.github.manasmods.tensura.registry.entity.MiscEntityTypes;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Elements;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.LineRace;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.SpiritWorld;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.SummonsConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.core.Wish;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Calls for players: who is a demon in Hell without a body, or a spirit in the Spirit World, sees a light now and then.
 * Standing in it answers the call; staying out of it lets it pass and costs nothing.
 * For demons this is what Tensura does when another player casts Summon Daemon, with people as the callers. Tensura has nothing
 * like it for players who are spirits: those calls are our own. A demon is called to a village in trouble, a spirit into Tensura's
 * spirit labyrinth, where it chooses whether to follow the caller out into the overworld.
 */
public final class Calls {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "tensura_anotherworld");
    static final Supplier<AttachmentType<Optional<Home>>> HOME = ATTACHMENTS.register("summoned_from",
        () -> AttachmentType.<Optional<Home>>builder(() -> Optional.empty()).serialize(Home.CODEC.optionalFieldOf("home").codec()).build());

    private static final double REACH = 1.8;
    private static final double NEARS = 7;
    private static final double FAR = 64;
    /** Seconds one stands in the light before the call is answered: nobody goes by walking through it. */
    private static final int STANDS = 3;
    private static final Map<UUID, Integer> WAIT = new HashMap<>();
    private static final Map<UUID, Offer> OFFERS = new HashMap<>();
    private static final Set<ServerPlayer> FALLEN = new LinkedHashSet<>();
    static final Map<UUID, Service> SERVICES = new HashMap<>();

    private Calls() {
    }

    private static final class Offer {
        private final Kin kin;
        private final ServerLevel level;
        private final Vec3 at;
        @Nullable
        private final Wish wish;
        private Entity light;
        private int left;
        private int stood;
        private final Places.Place place;
        @Nullable
        private Landing landing;
        /** For a spirit, who arrives in the labyrinth: the land before the tree they would leave it by. */
        @Nullable
        private Landing out;

        private Offer(Kin kin, ServerLevel level, Vec3 at, Places.Place place, @Nullable Wish wish) {
            this.place = place;
            this.kin = kin;
            this.level = level;
            this.at = at;
            this.wish = wish;
            this.left = SummonsConfig.CALL_STAYS.get();
        }

        private void look() {
            letGo();
            ServerLevel over = level.getServer().overworld();
            if (kin.demon()) {
                landing = Landing.at(over, Places.Sort.TROUBLED, place);
            } else {
                landing = Landing.in(Labyrinth.level(level.getServer()));
                out = Landing.at(over, Places.Sort.ENTRANCE, place);
            }
        }

        private boolean failed() {
            return landing != null && landing.failed() || out != null && out.failed();
        }

        private void letGo() {
            if (landing != null) {
                landing.release();
            }
            if (out != null) {
                out.release();
            }
        }

        private void end() {
            if (light != null) {
                light.discard();
            }
            letGo();
        }
    }

    public static void register(IEventBus modBus, IEventBus bus) {
        ATTACHMENTS.register(modBus);
        bus.addListener(EventPriority.HIGHEST, Calls::onDeath);
        bus.addListener(EventPriority.HIGH, Calls::onInteract);
        bus.addListener(EventPriority.LOWEST, Calls::onHurt);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> left(e.getEntity().getUUID()));
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player && player.getData(HOME).isPresent()) {
                Service.home(player, "message.tensura_anotherworld.call.while_away");
            }
        });
    }

    private static void left(UUID id) {
        WAIT.remove(id);
        Offer offer = OFFERS.remove(id);
        if (offer != null) {
            offer.end();
        }
        Service service = SERVICES.remove(id);
        if (service != null) {
            service.end();
        }
    }

    static void clear() {
        WAIT.clear();
        OFFERS.clear();
        SERVICES.clear();
        FALLEN.clear();
        Places.clear();
    }

    private static Places.Sort sort(Kin kin) {
        return kin.demon() ? Places.Sort.TROUBLED : Places.Sort.ENTRANCE;
    }

    /** What {@code player} can be called as, where they are and as they are now. */
    public static Optional<Kin> callable(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.getData(HOME).isPresent()) {
            return Optional.empty();
        }
        Optional<ManasRaceInstance> race = RaceAPI.getRaceFrom(player).getRace();
        if (race.isEmpty()) {
            return Optional.empty();
        }
        IExistence existence = Passing.existence(player);
        if (existence.getSummoner() != null || existence.getTemporaryOwner() != null || existence.getPermanentOwner() != null) {
            return Optional.empty();
        }
        if (player.level().dimension().equals(TensuraDimensions.HELL)) {
            return race.get().is(TensuraRaceTags.DAEMON) && existence.isSpiritualForm() ? Optional.of(Kin.DEMON) : Optional.empty();
        }
        if (player.level().dimension().equals(SpiritWorld.LEVEL) && race.get().getRace() instanceof LineRace line && line.spec().isSpiritBorn()) {
            return Elements.of(race.get()).map(Kin::new);
        }
        return Optional.empty();
    }

    static void second(MinecraftServer server) {
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            UUID id = player.getUUID();
            Service service = SERVICES.get(id);
            if (service != null) {
                service.second();
                continue;
            }
            Optional<Kin> kin = callable(player);
            Offer offer = OFFERS.get(id);
            if (offer != null) {
                if (kin.isEmpty() || !kin.get().equals(offer.kin) || player.level() != offer.level || !second(player, offer)) {
                    OFFERS.remove(id);
                    offer.end();
                    WAIT.put(id, between(player));
                }
            } else if (kin.isEmpty()) {
                WAIT.remove(id);
            } else if (SummonsConfig.CALLS.get() && player.level().getGameRules().getBoolean(TensuraGameRules.PLAYER_SUMMONING)) {
                // Looked for ahead of time, and the call waits for it: nobody is called to nowhere
                Places.next(server.overworld(), sort(kin.get()));
                int wait = WAIT.merge(id, SummonsConfig.FIRST_CALL.get(), (was, first) -> was - 1);
                if (wait <= 0 && !offer(player, kin.get(), null)) {
                    WAIT.put(id, 5);
                }
            }
        }
    }

    private static int between(ServerPlayer player) {
        int least = SummonsConfig.CALL_LEAST.get();
        return least + player.getRandom().nextInt(Math.max(1, SummonsConfig.CALL_MOST.get() - least + 1));
    }

    static void tick() {
        for (ServerPlayer player : List.copyOf(FALLEN)) {
            Service.home(player, "message.tensura_anotherworld.call.body_broken");
        }
        FALLEN.clear();
        Places.tick();
        List.copyOf(SERVICES.values()).forEach(Service::tick);
        for (Map.Entry<UUID, Offer> e : List.copyOf(OFFERS.entrySet())) {
            Offer offer = e.getValue();
            if (offer.landing != null) {
                BlockPos found = offer.landing.look();
                if (offer.out != null) {
                    offer.out.look();
                }
                ServerPlayer player = offer.level.getServer().getPlayerList().getPlayer(e.getKey());
                if (found != null && offer.stood >= STANDS && player != null && callable(player).filter(offer.kin::equals).isPresent()
                    && player.level() == offer.level) {
                    OFFERS.remove(e.getKey());
                    WAIT.put(e.getKey(), between(player));
                    Service service = Service.arrive(player, offer.kin, offer.landing.level(), found, offer.place, offer.out, offer.wish);
                    if (service == null) {
                        Places.forget(player.server.overworld(), sort(offer.kin), offer.place);
                    } else {
                        offer.out = null;
                        SERVICES.put(e.getKey(), service);
                    }
                    offer.end();
                }
            }
        }
    }

    /** Lights a call for {@code player}; false if there is no room near them, or nobody to call them yet. */
    public static boolean offer(ServerPlayer player, Kin kin, @Nullable Wish wish) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = Ground.near(level, player.position(), 8, 16);
        if (pos == null || OFFERS.containsKey(player.getUUID()) || SERVICES.containsKey(player.getUUID())) {
            return false;
        }
        Places.Place place = Places.next(level.getServer().overworld(), sort(kin));
        if (place == null || !kin.demon() && Labyrinth.level(level.getServer()) == null) {
            return false;
        }
        Places.taken(sort(kin));
        Offer offer = new Offer(kin, level, Vec3.atBottomCenterOf(pos), place, wish);
        SummoningBeam beam = new SummoningBeam(MiscEntityTypes.SUMMONING_BEAM.get(), level);
        beam.setLife(SummonsConfig.CALL_STAYS.get() * 20 + 200);
        beam.setSize(2F);
        offer.light = beam;
        offer.light.setPos(offer.at.add(0, 0.05, 0));
        Passing.mark(offer.light);
        level.addFreshEntity(offer.light);
        OFFERS.put(player.getUUID(), offer);
        level.playSound(null, offer.at.x, offer.at.y, offer.at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 3F, kin.demon() ? 0.7F : 1.3F);
        player.sendSystemMessage(Component.translatable("message.tensura_anotherworld.call." + (kin.demon() ? "demon" : "spirit"))
            .withStyle(kin.demon() ? ChatFormatting.RED : ChatFormatting.AQUA));
        return true;
    }

    /** False once the call is over. */
    private static boolean second(ServerPlayer player, Offer offer) {
        if (!offer.kin.demon()) {
            for (int i = 0; i < 6; i++) {
                offer.level.sendParticles(offer.kin.particle(), offer.at.x, offer.at.y + 1 + i * 2, offer.at.z, 6, 0.3, 0.8, 0.3, 0);
            }
            offer.level.sendParticles(ParticleTypes.END_ROD, offer.at.x, offer.at.y + 4, offer.at.z, 12, 0.3, 3, 0.3, 0.01);
        }
        double dx = player.getX() - offer.at.x;
        double dz = player.getZ() - offer.at.z;
        boolean in = dx * dx + dz * dz < REACH * REACH && Math.abs(player.getY() - offer.at.y) < 4;
        if (offer.stood >= STANDS && in) {
            // Answered: the way is being looked for
            if (offer.failed()) {
                Places.forget(player.server.overworld(), sort(offer.kin), offer.place);
                player.displayClientMessage(Component.translatable("message.tensura_anotherworld.call.lost"), true);
                return false;
            }
            player.displayClientMessage(Component.translatable("message.tensura_anotherworld.call.pulled"), true);
            return true;
        }
        if (!offer.kin.demon() && Labyrinth.level(player.server) == null) {
            return false;
        }
        if (--offer.left <= 0 || dx * dx + dz * dz > FAR * FAR) {
            player.displayClientMessage(Component.translatable("message.tensura_anotherworld.call.faded"), true);
            return false;
        }
        offer.stood = in ? offer.stood + 1 : 0;
        if (dx * dx + dz * dz < NEARS * NEARS && (offer.landing == null || offer.failed())) {
            // Who comes near is likely to answer, and shouldn't have to stand about for the way
            offer.look();
        }
        if (in) {
            player.displayClientMessage(Component.translatable("message.tensura_anotherworld.call.answering", STANDS - offer.stood + 1), true);
            offer.level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1F, 0.6F + 0.2F * offer.stood);
        } else {
            player.displayClientMessage(Component.translatable("message.tensura_anotherworld.call.waits",
                (int) Math.sqrt(player.distanceToSqr(offer.at)), offer.left), true);
        }
        return true;
    }

    /** A called one who falls isn't dead: the body breaks, and they are back where they were called from with all they carry. */
    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getData(HOME).isPresent()) {
            event.setCanceled(true);
            player.setHealth(player.getMaxHealth() / 2);
            IExistence existence = Passing.existence(player);
            existence.setSpiritualHealth(player.getAttributeValue(
                io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_SPIRITUAL_HEALTH) / 2);
            existence.markDirty();
            player.clearFire();
            player.fallDistance = 0;
            // Not inside the blow that felled them: its poison would still come after it
            FALLEN.add(player);
        }
    }

    private static void onHurt(LivingIncomingDamageEvent event) {
        Entity by = event.getSource().getEntity();
        if (by != null && !SERVICES.isEmpty()) {
            for (Service service : SERVICES.values()) {
                event.setAmount(service.softened(by, event.getEntity(), event.getAmount()));
            }
        }
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Service service = SERVICES.get(player.getUUID());
            if (service != null && service.isCaller(event.getTarget())) {
                service.ask();
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        }
    }

    /** Finds the place of the next call at once, for the command; false if there is none in this world. */
    public static boolean find(ServerPlayer player, Kin kin) {
        return Places.now(player.server.overworld(), sort(kin)) != null;
    }

    /** What the player chose on the screen. */
    public static void answer(ServerPlayer player, Service.Answer answer) {
        Service service = SERVICES.get(player.getUUID());
        if (service != null) {
            service.answer(answer);
        }
    }
}
