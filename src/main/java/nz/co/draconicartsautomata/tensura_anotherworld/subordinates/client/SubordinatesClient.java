package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.client;

import nz.co.draconicartsautomata.esicore.client.CharacterTabs;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import net.neoforged.bus.api.IEventBus;

/** Client side of Subordinates: the Subordinates tab of the Character screen (Draconic Arts Core's key, K by default). */
public final class SubordinatesClient {
    public SubordinatesClient(IEventBus modBus) {
        CharacterTabs.register(Subordinates.MOD_ID + ":subordinates", 40, SubordinatesTab::new);
    }
}
