package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LordMoves;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** What the great ones fight with: attacks that show their area about a second ahead, then strike all in it. Nothing here changes a block. */
abstract class AreaFight {
    static final int WARNING = 20;
    private final Mob mob;
    /** How far up and down an attack reaches. */
    private final double reach;
    private final List<Running> running = new ArrayList<>();

    AreaFight(Mob mob, double reach) {
        this.mob = mob;
        this.reach = reach;
    }

    /** Everyone it fights. */
    abstract List<LivingEntity> foes(ServerLevel level);

    /** Strikes one for a share of its strength. */
    abstract boolean strike(LivingEntity e, float share);

    abstract DustParticleOptions dust(float size);

    abstract ParticleOptions mote();

    /** Whatever it was doing ends. */
    void stop() {
        running.clear();
    }

    /** An attack under way; {@code tick} counts from 0, the first ticks being its warning. */
    @FunctionalInterface
    interface Attack {
        /** @return whether it is over */
        boolean tick(int tick);
    }

    private static final class Running {
        final Attack attack;
        int tick;

        Running(Attack attack) {
            this.attack = attack;
        }
    }

    /** What a patch does to whoever stands in it. */
    @FunctionalInterface
    interface Touch {
        void on(LivingEntity e, Vec3 centre);
    }

    final void run() {
        for (Running r : List.copyOf(running)) {
            if (r.attack.tick(r.tick++)) running.remove(r);
        }
    }

    final void start(Attack attack) {
        running.add(new Running(attack));
    }

    /** The ground at a place bursts. */
    final void burst(ServerLevel level, Vec3 at, double r, float share, SoundEvent sound) {
        Vec3 on = ground(level, at);
        start(tick -> {
            if (tick < WARNING) {
                if (tick % 5 == 0) ring(level, on, r, 0.9F);
                return false;
            }
            level.playSound(null, on.x, on.y, on.z, sound, mob.getSoundSource(), 2.0F, 0.8F);
            fill(level, on, r, 40, 1.2);
            hit(level, share, on, e -> LordMoves.inDisc(e.getX(), e.getZ(), on.x, on.z, r));
            return true;
        });
    }

    /** A patch that touches whoever stands in it twice a second, for a while. */
    final void patch(ServerLevel level, Vec3 on, double r, int ticks, Touch touch) {
        start(tick -> {
            if (tick % 5 == 0) ring(level, on, r, tick < WARNING ? 0.9F : 1.5F);
            if (tick < WARNING) return false;
            if (tick % 5 == 0) fill(level, on, r, (int) Math.min(30, 4 + r * 2), 0.2);
            if (tick % 10 == 0) {
                for (LivingEntity e : foes(level)) {
                    if (near(e, on) && LordMoves.inDisc(e.getX(), e.getZ(), on.x, on.z, r)) touch.on(e, on);
                }
            }
            return tick >= WARNING + ticks;
        });
    }

    /** Strikes all in an area; returns those it hurt. */
    final List<LivingEntity> hit(ServerLevel level, float share, Vec3 on, Predicate<LivingEntity> in) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : foes(level)) {
            if (near(e, on) && in.test(e) && strike(e, share)) out.add(e);
        }
        return out;
    }

    final boolean near(LivingEntity e, Vec3 on) {
        return Math.abs(e.getY() - on.y) < reach;
    }

    static void push(LivingEntity e, Vec3 by) {
        e.setDeltaMovement(e.getDeltaMovement().add(by));
        e.hurtMarked = true;
    }

    /** The top of the ground at or a little below a place. */
    static Vec3 ground(ServerLevel level, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at.x, at.y + 2, at.z).mutable();
        boolean open = false;
        for (int i = 0; i < 14; i++) {
            boolean solid = !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
            if (solid && open) return new Vec3(at.x, p.getY() + 1, at.z);
            open = !solid;
            p.move(0, -1, 0);
        }
        return at;
    }

    final void dot(ServerLevel level, Vec3 at, float size) {
        level.sendParticles(dust(size), at.x, at.y, at.z, 1, 0, 0, 0, 0);
    }

    /** A dot on the ground there, however uneven the land. */
    final void mark(ServerLevel level, Vec3 centre, double x, double z, float size) {
        dot(level, ground(level, new Vec3(x, centre.y, z)).add(0, 0.15, 0), size);
    }

    final void ring(ServerLevel level, Vec3 on, double r, float size) {
        int n = Mth.clamp((int) (r * 5), 8, 60);
        for (int i = 0; i < n; i++) mark(level, on, on.x + Math.cos(i * Math.PI * 2 / n) * r, on.z + Math.sin(i * Math.PI * 2 / n) * r, size);
    }

    final void ray(ServerLevel level, Vec3 on, double angle, double length, float size) {
        for (double d = 1; d <= length; d += 0.8) mark(level, on, on.x + Math.cos(angle) * d, on.z + Math.sin(angle) * d, size);
    }

    final void fill(ServerLevel level, Vec3 on, double r, int count, double up) {
        level.sendParticles(mote(), on.x, on.y + 0.3 + up / 2, on.z, count, r / 2, up / 2, r / 2, 0.03);
    }
}
