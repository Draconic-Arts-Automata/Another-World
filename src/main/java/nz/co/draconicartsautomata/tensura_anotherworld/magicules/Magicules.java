package nz.co.draconicartsautomata.tensura_anotherworld.magicules;

import com.mojang.serialization.MapCodec;
import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.esicore.magic.Magic;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.command.MagiculesCommands;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Birth;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.ConversionRule;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Evolution;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.network.MagiculePayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.DenseMagicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.MonsterBirths;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.MonsterCrowds;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.SaturationTicker;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Entry point for Magicules. */
public final class Magicules {
    public static final String MOD_ID = "tensura_anotherworld";

    /** In-world conversions from {@code data/<ns>/magicules/conversion/*.json}. */
    public static final DataRegistry<ConversionRule> CONVERSIONS =
            new DataRegistry<>(MOD_ID, "magicules/conversion", "conversion rule", ConversionRule.CODEC);

    /** Monsters that form where magicules are dense, from {@code data/<ns>/magicules/birth/*.json}. */
    public static final DataRegistry<Birth> BIRTHS = new DataRegistry<>(MOD_ID, "magicules/birth", "monster birth", Birth.CODEC);
    /** What becomes of creatures that live there, from {@code data/<ns>/magicules/evolution/*.json}. */
    public static final DataRegistry<Evolution> EVOLUTIONS = new DataRegistry<>(MOD_ID, "magicules/evolution", "evolution", Evolution.CODEC);

    public Magicules(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, MagiculesConfig.SPEC, "tensura_anotherworld-magicules-server.toml");
        container.registerConfig(ModConfig.Type.STARTUP, MachineSwitch.SPEC, "tensura_anotherworld-magicules-startup.toml");
        CONDITIONS.register("machine_enabled", () -> MachineSwitch.Enabled.CODEC);
        CONDITIONS.register(modBus);
        ModRegistries.register(modBus);
        CONVERSIONS.listen();
        BIRTHS.listen();
        EVOLUTIONS.listen();
        // other mods (Tool Forge's magicule mending...) read magic through esicore without depending on this one
        Magic.provide(new Magic.Source() {
            @Override
            public double density(Level level, BlockPos pos) {
                return TensuraBridge.density(level, pos);
            }

            @Override
            public double essence(LivingEntity entity) {
                return TensuraBridge.magicules(entity);
            }
        });
        modBus.addListener(Magicules::registerCapabilities);
        modBus.addListener(Magicules::creativeTabs);
        modBus.addListener(MagiculePayloads::register);
        NeoForge.EVENT_BUS.addListener(SaturationTicker::onLevelTick);
        NeoForge.EVENT_BUS.addListener(DenseMagicules::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(DenseMagicules::onEffect);
        NeoForge.EVENT_BUS.addListener(MonsterBirths::onJoin);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, MonsterCrowds::onSpawn);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, MonsterCrowds::onDeath);
        NeoForge.EVENT_BUS.addListener(MonsterCrowds::onLevelTick);
        NeoForge.EVENT_BUS.addListener(SaturationTicker::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(SaturationTicker::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(SaturationTicker::onLevelUnload);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> MagiculesCommands.register(event.getDispatcher()));
    }

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistries.INFUSER_ENTITY.get(),
                (be, side) -> be.automation());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistries.ALLOY_KILN_ENTITY.get(),
                (be, side) -> be.automation());
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            if (MachineSwitch.INFUSER.get()) event.accept(ModRegistries.INFUSER_ITEM);
            if (MachineSwitch.ALLOY_KILN.get()) event.accept(ModRegistries.ALLOY_KILN_ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(ModRegistries.MAGISTEEL_ORE_ITEM);
            event.accept(ModRegistries.DEEPSLATE_MAGISTEEL_ORE_ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(ModRegistries.RAW_MAGISTEEL);
        }
    }
}
