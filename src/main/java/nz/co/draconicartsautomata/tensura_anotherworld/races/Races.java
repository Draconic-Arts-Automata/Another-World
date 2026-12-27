package nz.co.draconicartsautomata.tensura_anotherworld.races;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.race.api.RaceEvents;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.tensura.config.ReincarnationConfig;
import java.util.ArrayList;
import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.command.RacesCommands;
import nz.co.draconicartsautomata.tensura_anotherworld.races.network.RacesPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.KeyPowers;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.RaceAbilities;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.RaceLines;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.RaceTrigger;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesBlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesItems;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Caravans;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Contracts;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.GreatBlows;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonFavour;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonSky;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.LairMaps;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.SpiritWorld;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Variants;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.gen.SpiritPlaces;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Races ({@code docs/design/11-races.md}): new races built into Tensura's race system - elementals (and the fairies
 * they become), insectars, kobolds, dragonoids - Tensura's lines lengthened, the Spirit World, the True Dragons and their lairs, settlements of the new
 * races (on the People mod's hamlets) and variants of Tensura's creatures.
 */
public final class Races {
    public static final String MOD_ID = "tensura_anotherworld";

    public Races(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, RacesConfig.SPEC, "tensura_anotherworld-races-common.toml");
        RaceLines.register(modBus);
        KeyPowers.register();
        RaceEvents.ACTIVATE_ABILITY.register((instance, entity) -> {
            KeyPowers.onActivate(instance, entity);
            return EventResult.pass();
        });
        RaceTrigger.register(modBus);
        RacesBlocks.register(modBus);
        RacesItems.register(modBus);
        RacesEntities.register(modBus);
        SpiritWorld.register(modBus);
        SpiritPlaces.register(modBus);
        Contracts.register(modBus);
        DragonFavour.register(modBus, NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(GreatBlows::pierce);
        DragonSky.register(NeoForge.EVENT_BUS);
        LairMaps.register(NeoForge.EVENT_BUS);
        Variants.register(modBus, NeoForge.EVENT_BUS);
        Caravans.register(NeoForge.EVENT_BUS);
        modBus.addListener(RacesPayloads::register);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(Races::offerStartingRaces));
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> offerStartingRaces());
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
                RaceAbilities.second(player);
                Contracts.second(player);
                DragonFavour.second(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> RacesCommands.register(event.getDispatcher()));
    }

    /** Our starting races join Tensura's race selection (and its random pick), whatever its config file lists. */
    private static void offerStartingRaces() {
        ReincarnationConfig config = ConfigRegistry.getConfig(ReincarnationConfig.class);
        ReincarnationConfig.Races races = config.Races;
        if (races.startingRaces.containsAll(RaceLines.STARTING) && races.randomRaces.containsAll(RaceLines.STARTING)) return;
        races.startingRaces = withOurs(races.startingRaces);
        races.randomRaces = withOurs(races.randomRaces);
        config.save();                                                           // ManasCore reads the file again whenever a player joins
    }

    private static List<String> withOurs(List<String> list) {
        List<String> out = new ArrayList<>(list);
        for (String id : RaceLines.STARTING) if (!out.contains(id)) out.add(id);
        return out;
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
