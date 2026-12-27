package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.nations.world.Travel;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.SubordinatesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Command;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Duty;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Subordinates on guard or patrol. Both use Tensura's own "wander" command with its centre at the post, so telling one
 * to follow or stay in any way (its right-click, Thought Communication, our orders) ends the duty. On duty it goes for
 * monsters near its post or round, gives up the chase when that leads too far off, and walks back.
 */
public final class Duties {
    /** A duty and the world it is in. */
    public record Post(Duty duty, String dimension) {
        public static final Post NONE = new Post(Duty.NONE, "");
        private static final Codec<Duty.Spot> SPOT = BlockPos.CODEC.xmap(p -> new Duty.Spot(p.getX(), p.getY(), p.getZ()), Duties::at);
        public static final Codec<Post> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("kind").forGetter((Post p) -> p.duty().kind().id()),
                SPOT.listOf().fieldOf("spots").forGetter((Post p) -> p.duty().spots()),
                Codec.INT.optionalFieldOf("next", 0).forGetter((Post p) -> p.duty().next()),
                Codec.STRING.fieldOf("dimension").forGetter(Post::dimension)
        ).apply(i, (kind, spots, next, dimension) -> new Post(new Duty(Duty.Kind.byId(kind), spots, next), dimension)));
    }

    /** How an order went. */
    enum Outcome {
        DONE,
        /** Its kind takes no such orders. */
        CANNOT,
        /** It works for the nation, which runs its day. */
        CITIZEN,
        /** Its round has as many stops as it may. */
        FULL
    }

    /** A guard keeps this near its post when there is nothing to fight; a stop counts as reached within this (squared). */
    private static final int KEEP = 6, REACHED_SQR = 9;

    private Duties() {
    }

    private static BlockPos at(Duty.Spot s) {
        return new BlockPos(s.x(), s.y(), s.z());
    }

    /** Its duty where it is now ({@link Duty#NONE} if it has none). */
    public static Duty duty(LivingEntity sub) {
        if (!sub.hasData(Subordinates.POST)) return Duty.NONE;
        Post p = sub.getData(Subordinates.POST);
        return p.dimension().equals(dimension(sub)) ? p.duty() : Duty.NONE;
    }

    private static String dimension(LivingEntity sub) {
        return sub.level().dimension().location().toString();
    }

    private static void set(LivingEntity sub, Duty duty) {
        if (duty.kind() == Duty.Kind.NONE) sub.removeData(Subordinates.POST);
        else sub.setData(Subordinates.POST, new Post(duty, dimension(sub)));
    }

    /** What it is doing: its duty, or Tensura's follow / stay / wander. */
    public static String doing(LivingEntity sub) {
        if (TensuraBridge.staysPut(sub)) return "stay";
        if (!TensuraBridge.wanders(sub)) return "follow";
        Duty d = duty(sub);
        return d.kind() == Duty.Kind.NONE ? "wander" : d.kind().id();
    }

    /** Carries out an order of {@code master}'s; guard and patrol are about where the master stands. */
    static Outcome order(ServerPlayer master, Mob sub, Command command) {
        if (command.isStance()) return TensuraBridge.setStance(sub, command.stance()) ? Outcome.DONE : Outcome.CANNOT;
        if (command == Command.FOLLOW || command == Command.STAY) {
            if (!TensuraBridge.commanded(sub)) return Outcome.CANNOT;
            set(sub, Duty.NONE);
            if (command == Command.STAY) TensuraBridge.stay(sub);
            else TensuraBridge.follow(sub);
            return Outcome.DONE;
        }
        if (citizen(master.server, master.getUUID(), sub)) return Outcome.CITIZEN;
        if (sub.level() != master.level()) return Outcome.CANNOT;
        Duty.Spot here = new Duty.Spot(master.getBlockX(), master.getBlockY(), master.getBlockZ());
        Duty was = duty(sub), now = command == Command.GUARD ? Duty.guard(here) : was.stop(here, SubordinatesConfig.PATROL_STOPS.get());
        if (now == was) return Outcome.FULL;
        if (!TensuraBridge.wander(sub, at(now.spot()))) return Outcome.CANNOT;
        set(sub, now);
        return Outcome.DONE;
    }

    /** Whether it works for its master's nation. */
    private static boolean citizen(MinecraftServer server, UUID master, Mob sub) {
        NationRecord nation = NationData.get(server).byOwner(master);
        return nation != null && nation.citizens.containsKey(sub.getUUID());
    }

    /** Once a second for each subordinate on duty. */
    static void tick(Mob sub, UUID owner) {
        Duty duty = duty(sub);
        if (duty.kind() == Duty.Kind.NONE || !(sub.level() instanceof ServerLevel level)) return;
        // told to follow or stay since, or taken into the nation (whose workers wander too: both would lead it about)
        if (!TensuraBridge.wanders(sub) || citizen(level.getServer(), owner, sub)) {
            set(sub, Duty.NONE);
            return;
        }
        if (sub.isPassenger()) return;
        double off = duty.distance(sub.getX(), sub.getY(), sub.getZ());
        boolean near = off <= SubordinatesConfig.GUARD_LEASH.get();
        if (SkillUse.foe(sub) != null) {
            if (near) return;
            TensuraBridge.dropTarget(sub);                                   // too far from its post: it lets them go
        } else if (near && TensuraBridge.stance(sub) != Command.PASSIVE.stance() && watch(sub, owner, duty)) {
            return;
        }
        BlockPos spot = at(duty.spot());
        if (duty.kind() == Duty.Kind.GUARD) {
            if (off > KEEP) Travel.reach(level, sub, spot, REACHED_SQR, spot);
            return;
        }
        if (level.isLoaded(spot) && !Travel.reach(level, sub, spot, REACHED_SQR, spot)) return;
        Duty on = duty.onward();                                             // there (or that stop is out of the loaded world)
        set(sub, on);
        TensuraBridge.wander(sub, at(on.spot()));
    }

    /** Goes for the nearest monster, or attacker of its master's side, near its post; false if there is none. */
    private static boolean watch(Mob sub, UUID owner, Duty duty) {
        int range = SubordinatesConfig.GUARD_RANGE.get();
        List<Mob> found = sub.level().getEntitiesOfClass(Mob.class, sub.getBoundingBox().inflate(range), m -> m != sub && m.isAlive()
                && duty.distance(m.getX(), m.getY(), m.getZ()) <= range && threat(m, owner) && !TensuraBridge.allied(sub, m) && sub.hasLineOfSight(m));
        found.stream().min(Comparator.comparingDouble(sub::distanceToSqr)).ifPresent(m -> TensuraBridge.attack(sub, m));
        return !found.isEmpty();
    }

    /** A monster nobody owns, or anything going for the master or one of its subordinates. */
    private static boolean threat(Mob m, UUID owner) {
        LivingEntity target = m.getTarget();
        if (target != null && (target.getUUID().equals(owner) || owner.equals(Tracking.owner(target)))) return true;
        return m instanceof Enemy && Tracking.owner(m) == null;
    }
}
