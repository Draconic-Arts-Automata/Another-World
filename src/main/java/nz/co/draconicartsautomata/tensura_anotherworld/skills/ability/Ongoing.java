package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Abilities that go on for a while after their use: a storm, a sun, gravity on a place. One of a kind for each user (a new
 * one ends the old); all end with their user's death, their leaving that world, and the server's stop.
 */
public final class Ongoing {
    /** One tick of it; false ends it early. */
    @FunctionalInterface
    interface Step {
        boolean tick(int age);
    }

    private static final class Running {
        final Use use;
        final Level level;
        final String id;
        final int ticks;
        final Step step;
        final Runnable end;
        int age;

        Running(Use use, String id, int ticks, Step step, Runnable end) {
            this.use = use;
            this.level = use.user().level();
            this.id = id;
            this.ticks = ticks;
            this.step = step;
            this.end = end;
        }
    }

    private static final List<Running> RUNNING = new ArrayList<>();

    private Ongoing() {
    }

    static void start(Use use, String id, int ticks, Step step, Runnable end) {
        for (Running r : List.copyOf(RUNNING)) if (r.use.user() == use.user() && r.id.equals(id)) stop(r);
        RUNNING.add(new Running(use, id, ticks, step, end));
    }

    static void start(Use use, String id, int ticks, Step step) {
        start(use, id, ticks, step, () -> {
        });
    }

    private static void stop(Running r) {
        if (RUNNING.remove(r)) r.end.run();
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Running r : List.copyOf(RUNNING)) {
            LivingEntity u = r.use.user();
            if (u.isRemoved() || !u.isAlive() || u.level() != r.level || r.age >= r.ticks || !r.step.tick(r.age++)) stop(r);
        }
    }

    public static void onStopped(ServerStoppedEvent event) {
        RUNNING.clear();
    }
}
