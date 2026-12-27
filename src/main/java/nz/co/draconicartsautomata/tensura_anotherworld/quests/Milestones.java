package nz.co.draconicartsautomata.tensura_anotherworld.quests;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import nz.co.draconicartsautomata.nations.api.EventNews;
import nz.co.draconicartsautomata.nations.core.BuildingDef;
import nz.co.draconicartsautomata.nations.core.RoadTier;
import nz.co.draconicartsautomata.nations.world.Construction;
import nz.co.draconicartsautomata.nations.world.EventRun;
import nz.co.draconicartsautomata.nations.world.HeldEvent;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.nations.world.RivalRecord;
import nz.co.draconicartsautomata.nations.world.Traffic;
import nz.co.draconicartsautomata.tensura_anotherworld.TensuraAnotherWorld;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.FormState;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.core.TownSteps;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.tensura.Awakening;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Variants;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.Rebirth;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.world.Soul;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Roster;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The mod's quiet advancements ({@code data/tensura_anotherworld/advancement/}: no toast, no page) that let a pack's
 * quests notice what a player did. What a player or nation is gets looked at every few seconds, so a step taken before
 * the quests existed counts too; what happens in a moment is given by the code it happens in ({@link #award}).
 */
public final class Milestones {
    /** Ticks between two looks at a player. */
    private static final int LOOK_EVERY = 100;
    /** Blocks from a rival's seat at which its town has been found. */
    private static final int RIVAL_NEAR = 80;
    /** Blocks of a kind broken in one tick that make it a vein. */
    private static final int VEIN = 4;

    private record Broken(long tick, int count) {
    }

    private static final Map<UUID, Broken> BROKEN = new HashMap<>();

    public Milestones() {
        NeoForge.EVENT_BUS.addListener(Milestones::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Milestones::onBreak);
        NeoForge.EVENT_BUS.addListener(Milestones::onDeath);
        NeoForge.EVENT_BUS.addListener(Milestones::onEvent);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> BROKEN.remove(event.getEntity().getUUID()));
    }

    /** Gives a player the quiet advancement {@code tensura_anotherworld:<id>}, if the pack has it. */
    public static void award(@Nullable ServerPlayer player, String id) {
        if (player != null) award(player, ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, id));
    }

    /** Any quiet advancement whose one criterion is {@code done}, a pack's own too. */
    static void award(ServerPlayer player, ResourceLocation id) {
        AdvancementHolder a = player.server.getAdvancements().get(id);
        if (a != null && !player.getAdvancements().getOrStartProgress(a).isDone()) player.getAdvancements().award(a, "done");
    }

    /** Whether a player has the quiet advancement {@code tensura_anotherworld:<id>}. */
    public static boolean has(ServerPlayer player, String id) {
        AdvancementHolder a = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, id));
        return a != null && player.getAdvancements().getOrStartProgress(a).isDone();
    }

    /** Gives it to a creature's master, if they are online. */
    public static void awardMaster(LivingEntity sub, String id) {
        UUID owner = Tracking.owner(sub);
        if (owner != null && sub.getServer() != null) award(sub.getServer().getPlayerList().getPlayer(owner), id);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || (player.tickCount + player.getId()) % LOOK_EVERY != 0) return;
        Awakening.steps(player).forEach(id -> award(player, id));
        Soul soul = player.getData(Rebirth.SOUL);
        if (soul.grade() > 0) award(player, "rebirth/ascended");
        if (!soul.locked().isEmpty()) award(player, "rebirth/kept");
        if (!Roster.of(player.server).of(player.getUUID()).isEmpty()) award(player, "subordinate/named");
        Forged.look(player);
        FormState form = player.getData(Forms.STATE);
        if (form.human() || form.forced().isPresent() || form.shift().isPresent()) award(player, "form/changed");
        NationRecord nation = NationData.get(player.server).byOwner(player.getUUID());
        if (nation != null) TownSteps.reached(town(player, nation)).forEach(step -> award(player, "nation/" + step));
    }

    private static TownSteps.Town town(ServerPlayer player, NationRecord nation) {
        Set<String> jobs = new HashSet<>(), zones = new HashSet<>(), gives = new HashSet<>(), stances = new HashSet<>();
        ServerLevel level = player.server.getLevel(nation.dimension);
        boolean child = false, traded = false, near = false;
        int expeditions = 0;
        for (NationRecord.Citizen c : nation.citizens.values()) {
            jobs.add(c.job(nation).id());
            expeditions += c.expeditions;
            Entity e = level == null ? null : level.getEntity(c.id);
            child |= e instanceof AgeableMob a && a.isBaby();
        }
        nation.zones.forEach(z -> zones.add(z.type().id()));
        for (NationRecord.Built b : nation.built) {
            BuildingDef def = Construction.def(b.building());
            if (def == null) continue;
            if (def.wallFeature()) {
                gives.add("wall_feature");
                continue;
            }
            gives.add("any");
            gives.addAll(def.provides().keySet());
            def.job().ifPresent(j -> gives.add("job:" + j));
        }
        for (RivalRecord r : NationData.get(player.server).rivals()) {
            near |= r.dimension == player.level().dimension() && r.seat.distToCenterSqr(player.getX(), r.seat.getY(), player.getZ()) < RIVAL_NEAR * RIVAL_NEAR;
            RivalRecord.Relation relation = r.relations.get(nation.owner);
            if (relation == null) continue;
            stances.add(relation.stance.id());
            traded |= relation.trades > 0;
        }
        List<RoadTier> tiers = Traffic.tiers();
        double paved = tiers.size() > 1 ? tiers.get(1).wear() : Double.MAX_VALUE;        // the first tier the masons lay
        boolean roads = nation.roadsOn && nation.wear.values().stream().anyMatch(w -> w >= paved);
        return new TownSteps.Town(nation.citizens.size(), jobs, zones, gives, nation.guests.size(), child, expeditions,
                nation.wall != null, roads, near, stances, traded, !nation.holdings.isEmpty());
    }

    /** Several blocks broken in one tick: a vein mined at once. */
    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        long now = player.serverLevel().getGameTime();
        Broken was = BROKEN.get(player.getUUID());
        int count = was != null && was.tick() == now ? was.count() + 1 : 1;
        BROKEN.put(player.getUUID(), new Broken(now, count));
        if (count == VEIN) award(player, "start/vein");
    }

    /** A nation's event is over: a festival counts for its leader, a contest or a tournament for the players who came first. */
    private static void onEvent(EventNews event) {
        if (event.change() != EventNews.Change.ENDED) return;
        EventRun run = event.run();
        PlayerList players = run.level().getServer().getPlayerList();
        String kind = run.def().kind();
        if (kind.equals("festival")) run.nation().ifPresent(n -> award(players.getPlayer(n.owner), "event/festival"));
        if (!kind.equals("contest") && !kind.equals("tournament")) return;
        run.event().places().forEach((id, place) -> {
            if (place == 1) run.event().entrant(id).flatMap(HeldEvent.Entrant::player).ifPresent(p -> award(players.getPlayer(p), "event/" + kind + "_won"));
        });
    }

    /** An elite or champion slain by a player or a player's subordinate. */
    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob dead) || dead.level().isClientSide || !dead.hasData(Variants.VARIANT)) return;
        if (dead.getData(Variants.VARIANT).rank() == Variants.Rank.COMMON || !(event.getSource().getEntity() instanceof LivingEntity killer)) return;
        if (killer instanceof ServerPlayer player) award(player, "found/elite");
        else awardMaster(killer, "found/elite");
    }
}
