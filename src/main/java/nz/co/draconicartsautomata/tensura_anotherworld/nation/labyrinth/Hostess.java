package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import io.github.manasmods.tensura.registry.dimension.TensuraDimensions;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.labyrinth.ILabyrinth;
import nz.co.draconicartsautomata.nations.core.BuildingDef;
import nz.co.draconicartsautomata.nations.world.Construction;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.MonsterBirths;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Stretch;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * How {@link Ramiris} is won over, and what she does once she is. She waits in her own labyrinth (Tensura's) past the
 * Colossus - whoever falls to it is let through as well as who fells it. She wants a new guardian's makings and sweets;
 * then she moves in with her friend's nation, and only with her there does its gate lead into a labyrinth.
 */
final class Hostess {
    /** What a player has done for her. */
    static final int STRANGER = 0, ASKED = 1, FRIEND = 2;
    /** Blocks within which a player calls her to a place, and one of her is enough. */
    private static final int NEAR = 48, ONE = 24;
    static final int TALK = 8;
    /** A new body for her guardian, and something for herself. */
    static final List<Stretch.Amount> WISHES = List.of(new Stretch.Amount("tensura:low_magisteel_ingot", 16),
            new Stretch.Amount("tensura:element_core_empty", 1), new Stretch.Amount("minecraft:cookie", 16));

    private Hostess() {
    }

    static Component says(String key, Object... args) {
        return Component.translatable("talk.tensura_anotherworld.ramiris." + key, args);
    }

    // ---- where she is ------------------------------------------------------------------------------------------------

    /** As a world opens: whoever had a gate before she had to be asked keeps it. */
    static void moveIn(MinecraftServer server) {
        Labyrinths all = Labyrinths.of(server);
        if (all.moved) return;
        for (NationRecord n : NationData.get(server).all()) if (planned(n)) all.of(n.owner).ramiris = true;
        all.moved = true;
        all.setDirty();
    }

    /** Every few seconds: she shows herself where somebody is near, and what seeps in at each gate is noted. */
    static void look(MinecraftServer server) {
        Labyrinths all = Labyrinths.of(server);
        ServerLevel hers = server.getLevel(TensuraDimensions.LABYRINTH);
        if (hers != null && !hers.players().isEmpty()) {
            ILabyrinth place = TensuraStorages.getLabyrinthFrom(hers);
            Vec3 in = place == null ? null : place.getPassedEntrancePos();
            if (in != null) show(hers, BlockPos.containing(in), null);
        }
        for (NationRecord n : NationData.get(server).all()) {
            ServerLevel level = server.getLevel(n.dimension);
            BlockPos gate = level == null ? null : gate(level, n);
            if (gate == null) continue;
            Labyrinths.House house = all.of(n.owner);
            double now = MonsterBirths.density(level, gate.getX() >> 4, gate.getZ() >> 4);
            if (Math.abs(now - house.magicules) > 0.02 * house.magicules) {
                house.magicules = now;
                all.setDirty();
            }
            if (!house.ramiris) continue;
            show(level, gate, n.owner);
            ServerPlayer leader = server.getPlayerList().getPlayer(n.owner);        // whose gate is older than she is has her too
            Milestones.award(leader, "ramiris/met");
            Milestones.award(leader, "ramiris/joined");
        }
    }

    /** Whether a nation has a gate, or builders at work on one. */
    private static boolean planned(NationRecord n) {
        return Labyrinth.built(n) || n.sites.stream().map(s -> Construction.def(s.building)).anyMatch(d -> d != null && d.provides().getOrDefault(Labyrinth.PROVIDES, 0) > 0);
    }

    /** A nation's gate, if it stands and is loaded. */
    private static @Nullable BlockPos gate(ServerLevel level, NationRecord n) {
        for (NationRecord.Built b : n.built) {
            BuildingDef def = Construction.def(b.building());
            if (def == null || def.provides().getOrDefault(Labyrinth.PROVIDES, 0) <= 0 || !level.isLoaded(b.origin())) continue;
            for (var step : def.steps()) {
                BlockPos at = Construction.worldPos(def, b.origin(), b.rotation(), step);
                if (level.isLoaded(at) && level.getBlockState(at).is(Labyrinth.GATE.get())) return at;
            }
        }
        return null;
    }

    private static void show(ServerLevel level, BlockPos at, @Nullable UUID house) {
        if (!level.hasNearbyAlivePlayer(at.getX(), at.getY(), at.getZ(), NEAR) || !level.getEntitiesOfClass(Ramiris.class, new AABB(at).inflate(ONE)).isEmpty()) return;
        BlockPos spot = beside(level, at);
        Ramiris r = spot == null ? null : Labyrinth.RAMIRIS.get().create(level);
        if (r == null) return;
        r.at(spot, house);
        level.addFreshEntity(r);
    }

    /** Room to hover close by, two blocks off if there is. */
    private static @Nullable BlockPos beside(ServerLevel level, BlockPos at) {
        for (int far = 2; far <= 5; far++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int side = -1; side <= 1; side++) {
                    BlockPos p = at.relative(d, far).relative(d.getClockWise(), side);
                    if (level.isLoaded(p) && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()
                            && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) return p;
                }
            }
        }
        return null;
    }

    // ---- talking to her ----------------------------------------------------------------------------------------------

    private static boolean has(Inventory bag, Stretch.Amount a) {
        return bag.countItem(Labyrinth.stack(a).getItem()) >= a.count();
    }

    private static @Nullable NationRecord leads(ServerPlayer player) {
        return NationData.get(player.server).byOwner(player.getUUID());
    }

    /** Opens what she has to say to a player, and what can be answered. */
    static void talk(ServerPlayer player, Ramiris her) {
        Labyrinths all = Labyrinths.of(player.server);
        int is = player.getData(Labyrinth.RAMIRIS_IS);
        NationRecord nation = leads(player), here = her.house() == null ? null : NationData.get(player.server).byOwner(her.house());
        boolean settled = nation != null && all.of(nation.owner).ramiris;
        List<Component> lines = new ArrayList<>();
        List<Stretch.Amount> wishes = List.of();
        String answer = "";
        if (here != null) {
            Labyrinths.House house = all.of(here.owner);
            lines.add(says("gate", here.name(), house.floors));
            lines.add(says(house.magicules < Run.FULLER_FROM ? "gate_thin" : "gate_dense", String.format(Locale.ROOT, "%,.0f", house.magicules)));
        } else if (is == STRANGER) {
            Milestones.award(player, "ramiris/met");
            lines.add(says("meet"));
            lines.add(says("meet_2"));
            answer = "ask";
        } else if (is == ASKED) {
            lines.add(says("wishes"));
            wishes = WISHES;
            if (WISHES.stream().allMatch(a -> has(player.getInventory(), a))) answer = "give";
        } else if (settled) {
            lines.add(says(Labyrinth.built(nation) ? "settled" : "settled_no_gate", nation.name()));
        } else if (nation != null) {
            lines.add(says("friend", nation.name()));
            answer = "come";
        } else lines.add(says("friend_no_nation"));
        PacketDistributor.sendToPlayer(player, new LabyrinthPayloads.Talk(her.getId(), lines, wishes, answer));
    }

    /** A player answered her. */
    static void answered(ServerPlayer player, int id, String answer) {
        if (!(player.level().getEntity(id) instanceof Ramiris her) || her.house() != null || !her.closerThan(player, TALK) || player.isSpectator()) return;
        int is = player.getData(Labyrinth.RAMIRIS_IS);
        if (answer.equals("ask") && is == STRANGER) player.setData(Labyrinth.RAMIRIS_IS, ASKED);
        else if (answer.equals("give") && is == ASKED) {
            Inventory bag = player.getInventory();
            if (!WISHES.stream().allMatch(a -> has(bag, a))) return;
            for (Stretch.Amount a : WISHES) {
                ItemStack what = Labyrinth.stack(a);
                bag.clearOrCountMatchingItems(s -> s.is(what.getItem()), a.count(), player.inventoryMenu.getCraftSlots());
            }
            player.containerMenu.broadcastChanges();
            player.setData(Labyrinth.RAMIRIS_IS, FRIEND);
            Milestones.award(player, "ramiris/friend");
            her.playSound(SoundEvents.PLAYER_LEVELUP, 0.7F, 1.5F);
        } else if (answer.equals("come") && is == FRIEND) {
            NationRecord nation = leads(player);
            Labyrinths all = Labyrinths.of(player.server);
            if (nation == null || all.of(nation.owner).ramiris) return;
            all.of(nation.owner).ramiris = true;
            all.setDirty();
            Milestones.award(player, "ramiris/joined");
            her.playSound(SoundEvents.PORTAL_TRAVEL, 0.2F, 1.8F);
        } else return;
        talk(player, her);
    }
}
