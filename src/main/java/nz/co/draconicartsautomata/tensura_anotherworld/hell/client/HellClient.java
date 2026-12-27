package nz.co.draconicartsautomata.tensura_anotherworld.hell.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;

public final class HellClient {
   public HellClient(IEventBus modBus) {
      modBus.addListener((RegisterDimensionSpecialEffectsEvent event) -> event.register(HellSky.ID, new HellSky()));
   }
}
