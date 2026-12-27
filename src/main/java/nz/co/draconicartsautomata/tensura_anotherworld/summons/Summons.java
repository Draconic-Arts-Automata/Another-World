package nz.co.draconicartsautomata.tensura_anotherworld.summons;

import nz.co.draconicartsautomata.tensura_anotherworld.summons.command.SummonsCommands;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.network.CallPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.Summoning;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Summoning by people who aren't players: they call spirits and demons to fight for them, some call a demon at night, and they
 * call a player who is a demon or a spirit, as other players would on a server.
 */
public final class Summons {
    public Summons(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SummonsConfig.SPEC, "tensura_anotherworld-summons-common.toml");
        modBus.addListener(CallPayloads::register);
        Summoning.register(modBus, NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> SummonsCommands.register(event.getDispatcher()));
    }
}
