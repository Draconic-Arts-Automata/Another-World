package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Joins the parts of this package to the game's events. */
public final class Summoning {
    private Summoning() {
    }

    public static void register(IEventBus modBus, IEventBus bus) {
        Calls.register(modBus, bus);
        bus.addListener(Passing::onJoin);
        bus.addListener(Passing::onHurt);
        bus.addListener(Passing::onGrief);
        bus.addListener(Gifted::onEntityTick);
        bus.addListener(Gifted::onTarget);
        bus.addListener(NightCallers::onDamage);
        bus.addListener(NightCallers::onDeath);
        bus.addListener((ServerTickEvent.Post event) -> {
            Rite.tickAll();
            Calls.tick();
            if (event.getServer().getTickCount() % 20 == 0) {
                Gifted.second();
                NightCallers.second(event.getServer());
                Calls.second(event.getServer());
            }
        });
        bus.addListener((ServerStoppedEvent event) -> {
            Rite.clear();
            Gifted.clear();
            NightCallers.clear();
            Calls.clear();
        });
    }
}
