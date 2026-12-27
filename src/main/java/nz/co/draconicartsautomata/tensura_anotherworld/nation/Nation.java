package nz.co.draconicartsautomata.tensura_anotherworld.nation;

import nz.co.draconicartsautomata.esicore.mobility.Mobility;
import nz.co.draconicartsautomata.nations.Nations;
import nz.co.draconicartsautomata.nations.api.CitizenMealEvent;
import nz.co.draconicartsautomata.nations.api.CitizenWorkEvent;
import nz.co.draconicartsautomata.nations.api.Citizenship;
import nz.co.draconicartsautomata.tensura_anotherworld.TensuraAnotherWorld;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.arena.Contests;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.AdventurersGuild;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.Labyrinth;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.tensura.TensuraMobility;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesItems;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Stat;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Appetite;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * SlimePack's nations: the nations framework ({@code nations} mod) with Tensura's people. Registers the Tensura
 * {@link Citizenship}, how players join rival nations ({@link Allegiance}), what bringing back the dead takes ({@link Homecoming}),
 * the adventurers' guild ({@link AdventurersGuild}), what a match may do ({@link Contests}), the labyrinth ({@link Labyrinth}), Tensura bodies' and skills' ways of getting to work, subordinates' growth from work and meals,
 * and the aliases that load what older worlds saved under this mod's ids. Buildings, styles, tiers, guests and rival
 * peoples are this mod's data ({@code data/tensura_anotherworld/nation/}).
 */
public final class Nation {
    /** What the nation module registered here before the framework took it over (now {@code nations:<id>}). */
    private static final List<String> MOVED_BLOCKS = List.of("core", "large_bed", "depot");
    private static final List<String> MOVED_ITEMS = List.of("core", "large_bed", "depot", "zoning_wand", "invitation");

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TensuraAnotherWorld.MOD_ID);
    /** The two jewels of the crown and the crown itself; the pack that has the mods they are made of gives their recipes. */
    public static final DeferredItem<Item> JEWEL_OF_INDUSTRY = ITEMS.registerSimpleItem("jewel_of_industry", new Item.Properties().rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> JEWEL_OF_MYSTERIES = ITEMS.registerSimpleItem("jewel_of_mysteries", new Item.Properties().rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<CrownItem> CROWN = ITEMS.registerItem("crown_of_nations", CrownItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    public Nation(IEventBus modBus, ModContainer container) {
        ITEMS.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, NationExtrasConfig.SPEC, "tensura_anotherworld-nation-common.toml");
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().equals(RacesItems.TAB.getKey())) {
                ITEMS.getEntries().forEach(item -> event.accept(item.get()));
                event.accept(Labyrinth.GATE.get());
            }
        });
        NeoForge.EVENT_BUS.addListener(CrownItem::onPlayerTick);
        Citizenship.register(new TensuraBridge());
        Nations.membership(new Allegiance());
        Nations.revival(new Homecoming());
        Allegiance.listen(NeoForge.EVENT_BUS);
        AdventurersGuild.register(modBus, NeoForge.EVENT_BUS);
        Contests.register();
        Labyrinth.register(modBus, NeoForge.EVENT_BUS);
        Mobility.register(new TensuraMobility());
        NeoForge.EVENT_BUS.addListener(TensuraMobility::onJoin);
        NeoForge.EVENT_BUS.addListener(Nation::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Nation::onWork);
        NeoForge.EVENT_BUS.addListener(Nation::onMeal);
        MOVED_BLOCKS.forEach(id -> alias(BuiltInRegistries.BLOCK, id));
        MOVED_ITEMS.forEach(id -> alias(BuiltInRegistries.ITEM, id));
        alias(BuiltInRegistries.BLOCK_ENTITY_TYPE, "depot");
        alias(BuiltInRegistries.DATA_COMPONENT_TYPE, "wand_state");
    }

    private static void alias(Registry<?> registry, String id) {
        registry.addAlias(ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, id), ResourceLocation.fromNamespaceAndPath(Nations.MOD_ID, id));
    }

    /** Once a second: skill flyers pay for the air time and land when done. */
    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % 20 == 0) TensuraMobility.tick(level);
    }

    /** A subordinate grows from what it does at its job. */
    private static void onWork(CitizenWorkEvent event) {
        Stat stat = switch (event.kind()) {
            case BLOCKS_BROKEN -> Stat.BLOCKS_BROKEN;
            case BLOCKS_MINED -> Stat.BLOCKS_MINED;
            case ITEMS_SMELTED -> Stat.ITEMS_SMELTED;
            case ITEMS_CRAFTED -> Stat.ITEMS_CRAFTED;
        };
        Tracking.worked(event.worker(), stat, event.amount());
    }

    /** A subordinate's meal at the nation's table counts for its appetite and the meat it grows from. */
    private static void onMeal(CitizenMealEvent event) {
        Appetite.ate(event.eater(), event.eaten(), event.full(), event.time());
    }
}
