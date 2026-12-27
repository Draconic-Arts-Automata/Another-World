package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.client;

import nz.co.draconicartsautomata.esicore.client.CharacterTabs;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.Rebirth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;

/** Client side of Rebirth: the Soul tab of the Character screen (Draconic Arts Core's key, K by default). */
public final class RebirthClient {
    public RebirthClient(IEventBus modBus) {
        CharacterTabs.register(Rebirth.MOD_ID + ":soul", 10, SoulTab::new);
    }
}
