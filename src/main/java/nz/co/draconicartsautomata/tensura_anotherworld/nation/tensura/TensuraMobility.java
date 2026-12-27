package nz.co.draconicartsautomata.tensura_anotherworld.nation.tensura;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.battlewill.utility.AirFlightArt;
import io.github.manasmods.tensura.ability.battlewill.utility.InstantMoveArt;
import io.github.manasmods.tensura.ability.magic.aspectual.misc.FlightMagic;
import io.github.manasmods.tensura.ability.magic.spiritual.space.TeleportMagic;
import io.github.manasmods.tensura.ability.skill.common.GravityFlightSkill;
import io.github.manasmods.tensura.ability.subclass.ISpatialMovement;
import io.github.manasmods.tensura.entity.template.subclass.IClimbing;
import io.github.manasmods.tensura.entity.template.subclass.IFlying;
import io.github.manasmods.tensura.entity.template.subclass.ITeleportation;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import nz.co.draconicartsautomata.esicore.mobility.Mobility;
import nz.co.draconicartsautomata.nations.world.Jobs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * How Tensura creatures get places besides walking ({@link Mobility} source). Bodies: climbers ({@link IClimbing})
 * climb, flyers ({@link IFlying}) take off, teleporters ({@link ITeleportation}) blink - free. Skills: spatial
 * movement (warp), Teleport Magic and Instant Move teleport; Gravity Flight, Flight Magic and Air Flight fly - each
 * paying its own magicule / aura cost from the creature's pool, and only while it can.
 * <p>
 * Skill flight on a walking body swaps its movement and pathfinding for flying ones and lifts gravity; it lasts
 * while it's asked for again within {@link #KEEP_FLYING} ticks and paid each second, then the creature glides down
 * and lands. A creature saved mid-flight is put back on its feet when it loads. A body other mods declare can fly (a
 * winged form) flies the same way, free, while it still can.
 */
public final class TensuraMobility implements Mobility.Source {
    /** Kept on a skill-flying creature so a reload can land it (the swapped controls aren't saved). */
    public static final String FLYING_TAG = "nation_flying";
    private static final int KEEP_FLYING = 60;
    /** Seconds of flight a creature must be able to pay for to take off. */
    private static final int TAKE_OFF_SECONDS = 5;
    private static final double INSTANT_MOVE_RANGE = 16;

    /** A creature in skill flight: its walking controls, the skill paying, last asked for, landing. */
    private static final class Flight {
        final MoveControl move;
        final PathNavigation navigation;
        /** The skill paying for it, or null for a body that flies by itself. */
        final @Nullable ManasSkillInstance skill;
        long lastWanted;
        boolean landing;

        Flight(MoveControl move, PathNavigation navigation, ManasSkillInstance skill, long now) {
            this.move = move;
            this.navigation = navigation;
            this.skill = skill;
            this.lastWanted = now;
        }
    }

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();

    @Override
    public Set<Mobility.Kind> kinds(LivingEntity e) {
        Set<Mobility.Kind> out = EnumSet.noneOf(Mobility.Kind.class);
        if (e instanceof IClimbing) out.add(Mobility.Kind.CLIMB);
        if ((e instanceof IFlying f && f.canFly()) || FLIGHTS.containsKey(e.getUUID()) || flightSkill(e).isPresent()
                || Mobility.declared(e).contains(Mobility.Kind.FLY)) out.add(Mobility.Kind.FLY);
        if (e instanceof ITeleportation || teleportSkill(e, 0).isPresent()) out.add(Mobility.Kind.TELEPORT);
        return out;
    }

    @Override
    public boolean travel(Mob mob, BlockPos target, Mobility.Kind kind) {
        return switch (kind) {
            case CLIMB -> {
                Jobs.walkTo(mob, target);
                yield mob instanceof IClimbing;
            }
            case FLY -> fly(mob, target);
            case TELEPORT -> teleport(mob, target);
        };
    }

    // ---- teleporting ---------------------------------------------------------------------------

    private boolean teleport(Mob mob, BlockPos to) {
        double x = to.getX() + 0.5, y = to.getY(), z = to.getZ() + 0.5;
        if (mob instanceof ITeleportation t) {
            t.teleport(mob, x, y, z);
            return true;
        }
        double distance = Math.sqrt(mob.distanceToSqr(x, y, z));
        Optional<ManasSkillInstance> skill = teleportSkill(mob, distance);
        if (skill.isEmpty() || !pay(mob, cost(mob, skill.get(), distance))) return false;
        ISpatialMovement.warp(mob, x, y, z);
        return true;
    }

    /** A learned skill that can carry the creature {@code distance} blocks now, with what it costs payable. */
    private static Optional<ManasSkillInstance> teleportSkill(LivingEntity e, double distance) {
        for (ManasSkillInstance s : SkillAPI.getSkillsFrom(e).getLearnedSkills()) {
            boolean can = (s.getSkill() instanceof ISpatialMovement m && m.canWarp(s, e)) || s.getSkill() instanceof TeleportMagic
                    || (s.getSkill() instanceof InstantMoveArt && distance <= INSTANT_MOVE_RANGE);
            if (can && affordable(e, cost(e, s, distance))) return Optional.of(s);
        }
        return Optional.empty();
    }

    /** {magicules, aura} a teleport of {@code distance} costs with this skill. */
    private static double[] cost(LivingEntity e, ManasSkillInstance s, double distance) {
        if (s.getSkill() instanceof ISpatialMovement m && m.canWarp(s, e)) return new double[]{m.getWarpCost(distance), 0};
        if (s.getSkill() instanceof TensuraSkill t) return new double[]{t.getMagiculeCost(e, s, 0), t.getAuraCost(e, s, 0)};
        return new double[]{0, 0};
    }

    // ---- flying --------------------------------------------------------------------------------

    private boolean fly(Mob mob, BlockPos target) {
        long now = mob.level().getGameTime();
        if (mob instanceof IFlying f && f.canFly()) {
            f.setFlying(true);
            f.switchNavigator(mob, true);
            Jobs.walkTo(mob, target);
            return true;
        }
        Flight flight = FLIGHTS.get(mob.getUUID());
        if (flight == null) {
            // a body that can fly (a winged form other mods declare) flies free; otherwise a skill pays for it
            Optional<ManasSkillInstance> skill = Mobility.declared(mob).contains(Mobility.Kind.FLY) ? Optional.empty() : flightSkill(mob);
            if (skill.isEmpty() && !Mobility.declared(mob).contains(Mobility.Kind.FLY)) return false;
            flight = new Flight(mob.moveControl, mob.navigation, skill.orElse(null), now);
            mob.moveControl = new FlyingMoveControl(mob, 20, true);
            FlyingPathNavigation air = new FlyingPathNavigation(mob, mob.level());
            air.setCanOpenDoors(false);
            air.setCanFloat(true);
            mob.navigation = air;
            mob.setNoGravity(true);
            mob.addTag(FLYING_TAG);
            FLIGHTS.put(mob.getUUID(), flight);
        }
        flight.lastWanted = now;
        flight.landing = false;
        mob.getNavigation().moveTo(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 1.0);
        return true;
    }

    /** A learned flight skill the creature can keep up for a few seconds. */
    private static Optional<ManasSkillInstance> flightSkill(LivingEntity e) {
        for (ManasSkillInstance s : SkillAPI.getSkillsFrom(e).getLearnedSkills()) {
            if (!(s.getSkill() instanceof GravityFlightSkill || s.getSkill() instanceof FlightMagic || s.getSkill() instanceof AirFlightArt)) continue;
            double[] perSecond = cost(e, s, 0);
            if (affordable(e, new double[]{perSecond[0] * TAKE_OFF_SECONDS, perSecond[1] * TAKE_OFF_SECONDS})) return Optional.of(s);
        }
        return Optional.empty();
    }

    /** Once a second: skill flyers pay for the air time, glide down when no longer needed or out of energy, land. */
    public static void tick(ServerLevel level) {
        long now = level.getGameTime();
        Iterator<Map.Entry<UUID, Flight>> it = FLIGHTS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Flight> e = it.next();
            Entity entity = level.getEntity(e.getKey());
            if (entity == null) continue;                            // another level, or unloaded (landed on load)
            Flight flight = e.getValue();
            if (!(entity instanceof Mob mob) || !mob.isAlive()) {
                it.remove();
                continue;
            }
            boolean paid = flight.skill == null ? Mobility.declared(mob).contains(Mobility.Kind.FLY) : pay(mob, cost(mob, flight.skill, 0));
            if (!flight.landing && (now - flight.lastWanted > KEEP_FLYING || !paid)) {
                flight.landing = true;
            }
            if (!flight.landing) continue;
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, mob.getBlockX(), mob.getBlockZ());
            if (mob.getY() - ground <= 1.2) {
                land(mob, flight);
                it.remove();
            } else {
                mob.getNavigation().moveTo(mob.getX(), ground, mob.getZ(), 1.0);
            }
        }
    }

    private static void land(Mob mob, Flight flight) {
        mob.moveControl = flight.move;
        mob.navigation = flight.navigation;
        mob.setNoGravity(false);
        mob.resetFallDistance();
        mob.removeTag(FLYING_TAG);
    }

    /** A creature saved in skill flight comes back on its feet (its walking controls are rebuilt on load). */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Mob mob && mob.getTags().contains(FLYING_TAG)
                && !FLIGHTS.containsKey(mob.getUUID())) {
            mob.setNoGravity(false);
            mob.resetFallDistance();
            mob.removeTag(FLYING_TAG);
        }
    }

    public static boolean flying(LivingEntity e) {
        return FLIGHTS.containsKey(e.getUUID()) || (e instanceof IFlying f && f.isFlying());
    }

    // ---- energy --------------------------------------------------------------------------------

    private static boolean affordable(LivingEntity e, double[] cost) {
        IExistence ex = TensuraStorages.getExistenceFrom(e);
        return ex != null && ex.getMagicule() >= cost[0] && ex.getAura() >= cost[1];
    }

    private static boolean pay(LivingEntity e, double[] cost) {
        IExistence ex = TensuraStorages.getExistenceFrom(e);
        if (ex == null || ex.getMagicule() < cost[0] || ex.getAura() < cost[1]) return false;
        ex.setMagicule(ex.getMagicule() - cost[0]);
        ex.setAura(ex.getAura() - cost[1]);
        ex.markDirty();
        return true;
    }
}
