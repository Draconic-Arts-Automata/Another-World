package nz.co.draconicartsautomata.tensura_anotherworld.races.registry;

import java.util.EnumMap;
import java.util.Map;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.item.DragonScaleItem;
import nz.co.draconicartsautomata.tensura_anotherworld.races.item.ElementCoreItem;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonKind;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Items: what the lines' evolutions call for, the Spirit World's spirit stone, the blocks. */
public final class RacesItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Races.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Races.MOD_ID);

    public static final DeferredItem<Item> SPIRIT_STONE = ITEMS.registerSimpleItem("spirit_stone");
    /** A vessel an elemental incarnates into, becoming a pixie. */
    public static final DeferredItem<Item> FAIRY_VESSEL = ITEMS.registerSimpleItem("fairy_vessel", new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    /** Heartwood of a Dryas tree, which an elemental takes as its body, becoming a dryad. */
    public static final DeferredItem<Item> DRYAS_HEARTWOOD = ITEMS.registerSimpleItem("dryas_heartwood", new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    /** What a queen breed is raised on. */
    public static final DeferredItem<Item> ROYAL_JELLY = ITEMS.registerSimpleItem("royal_jelly", new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.8F).alwaysEdible().build()));
    /** A True Dragon's power, held: what makes a dragonoid. */
    public static final DeferredItem<Item> TRUE_DRAGON_FACTOR = ITEMS.registerSimpleItem("true_dragon_factor", new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    /** The core an elemental lord leaves. */
    public static final DeferredItem<Item> ELEMENTAL_LORD_CORE = ITEMS.registerSimpleItem("elemental_lord_core", new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

    /** The cores Tensura has none of: what a lord of light or darkness leaves; used, each lets a little of its element out. */
    public static final DeferredItem<ElementCoreItem> ELEMENT_CORE_LIGHT = core(Affinity.LIGHT), ELEMENT_CORE_DARKNESS = core(Affinity.DARKNESS);

    /** What each True Dragon gives those it favours: they call it by it. */
    public static final Map<DragonKind, DeferredItem<DragonScaleItem>> SCALES = new EnumMap<>(DragonKind.class);

    static {
        for (DragonKind kind : DragonKind.values()) SCALES.put(kind, ITEMS.registerItem(kind.getSerializedName() + "_scale",
                p -> new DragonScaleItem(p.stacksTo(1).rarity(Rarity.EPIC).fireResistant(), kind)));
        egg("kobold", 0xB5713A, 0x1F6F6A);
        egg("pixie", 0xF29AC6, 0xBFE6F2);
        egg("dryad", 0x2F7D32, 0x5B4630);
        egg("insectar", 0x24509A, 0xD8A934);
    }

    private static void egg(String wild, int back, int spots) {
        ITEMS.registerItem("wild_" + wild + "_spawn_egg", p -> new DeferredSpawnEggItem(RacesEntities.WILD.get(wild), back, spots, p));
    }

    private static DeferredItem<ElementCoreItem> core(Affinity element) {
        return ITEMS.registerItem("element_core_" + element.getSerializedName(), p -> new ElementCoreItem(p.stacksTo(16).rarity(Rarity.UNCOMMON), element));
    }

    static {
        ITEMS.registerSimpleBlockItem(RacesBlocks.SPIRIT_ROCK);
        ITEMS.registerSimpleBlockItem(RacesBlocks.SPIRIT_STONE_ORE);
        ITEMS.registerSimpleBlockItem(RacesBlocks.DRYAS_LOG);
        ITEMS.registerSimpleBlockItem(RacesBlocks.DRYAS_LEAVES);
        ITEMS.registerSimpleBlockItem(RacesBlocks.DRYAS_SAPLING);
        ITEMS.registerSimpleBlockItem(RacesBlocks.ELEMENTAL_SHRINE);
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.tensura_anotherworld"))
            .icon(() -> new ItemStack(FAIRY_VESSEL.get()))
            .displayItems((params, out) -> ITEMS.getEntries().forEach(e -> out.accept(e.get())))
            .build());

    private RacesItems() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
