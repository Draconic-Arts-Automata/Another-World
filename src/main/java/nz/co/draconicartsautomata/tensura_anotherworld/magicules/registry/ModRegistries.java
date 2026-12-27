package nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry;

import com.mojang.serialization.Codec;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.AlloyKilnBlock;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.AlloyKilnBlockEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.AlloyKilnMenu;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.InfuserBlock;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.InfuserBlockEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.InfuserMenu;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine.InfusionRecipe;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Absorption;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.Saturation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Everything Magicules registers. */
public final class ModRegistries {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Magicules.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Magicules.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Magicules.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Magicules.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Magicules.MOD_ID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, Magicules.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Magicules.MOD_ID);

    /** Our share of a chunk's base maximum; see {@link Saturation}. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Saturation>> SATURATION = ATTACHMENTS.register(
            "saturation", () -> AttachmentType.builder(() -> Saturation.NONE).serialize(Saturation.CODEC).build());

    /** What each block of a chunk has absorbed; see {@link Absorption}. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Absorption>> ABSORPTION = ATTACHMENTS.register(
            "absorption", () -> AttachmentType.builder(Absorption::new).serialize(Absorption.CODEC, a -> !a.isEmpty()).build());

    /** How long a wild monster has lived in dense magicules, in seconds as they count at the least density. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Double>> EXPOSURE = ATTACHMENTS.register(
            "exposure", () -> AttachmentType.builder(() -> 0.0).serialize(Codec.DOUBLE).build());

    /** What of a chunk's {@link #SATURATION} its creatures would have added without its players. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Double>> OTHERS_SHARE = ATTACHMENTS.register(
            "others_share", () -> AttachmentType.builder(() -> 0.0).serialize(Codec.DOUBLE).build());

    /** Only on a monster that dense magicules brought forth: when somebody was last near it (game time). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> BORN = ATTACHMENTS.register(
            "born", () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).build());

    /** Seconds of magicules too dense for them behind a player; a new life starts at none. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> BAD_AIR = ATTACHMENTS.register(
            "bad_air", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());

    public static final DeferredBlock<InfuserBlock> INFUSER = BLOCKS.register("infuser", () -> new InfuserBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.5f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> INFUSER_ITEM = ITEMS.registerSimpleBlockItem(INFUSER, new Item.Properties());

    /** Magic ore steeped further: forms from magic ore at very high density. */
    public static final DeferredBlock<DropExperienceBlock> MAGISTEEL_ORE = BLOCKS.register("magisteel_ore", () -> new DropExperienceBlock(
            UniformInt.of(3, 7), BlockBehaviour.Properties.ofFullCopy(Blocks.DIAMOND_ORE).mapColor(MapColor.COLOR_LIGHT_BLUE)));
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_MAGISTEEL_ORE = BLOCKS.register("deepslate_magisteel_ore", () -> new DropExperienceBlock(
            UniformInt.of(3, 7), BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE).mapColor(MapColor.COLOR_LIGHT_BLUE)));
    public static final DeferredItem<BlockItem> MAGISTEEL_ORE_ITEM = ITEMS.registerSimpleBlockItem(MAGISTEEL_ORE, new Item.Properties());
    public static final DeferredItem<BlockItem> DEEPSLATE_MAGISTEEL_ORE_ITEM = ITEMS.registerSimpleBlockItem(DEEPSLATE_MAGISTEEL_ORE, new Item.Properties());
    /** Magisteel ore's drop: melts into 4 magisteel in a kiln. */
    public static final DeferredItem<Item> RAW_MAGISTEEL = ITEMS.registerSimpleItem("raw_magisteel");

    public static final DeferredBlock<AlloyKilnBlock> ALLOY_KILN = BLOCKS.register("alloy_kiln", () -> new AlloyKilnBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.5f).sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> ALLOY_KILN_ITEM = ITEMS.registerSimpleBlockItem(ALLOY_KILN, new Item.Properties());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InfuserBlockEntity>> INFUSER_ENTITY =
            BLOCK_ENTITIES.register("infuser", () -> BlockEntityType.Builder.of(InfuserBlockEntity::new, INFUSER.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<InfuserMenu>> INFUSER_MENU =
            MENUS.register("infuser", () -> IMenuTypeExtension.create(InfuserMenu::new));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AlloyKilnBlockEntity>> ALLOY_KILN_ENTITY =
            BLOCK_ENTITIES.register("alloy_kiln", () -> BlockEntityType.Builder.of(AlloyKilnBlockEntity::new, ALLOY_KILN.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<AlloyKilnMenu>> ALLOY_KILN_MENU =
            MENUS.register("alloy_kiln", () -> IMenuTypeExtension.create(AlloyKilnMenu::new));

    public static final DeferredHolder<RecipeType<?>, RecipeType<InfusionRecipe>> INFUSION =
            RECIPE_TYPES.register("infusion", () -> RecipeType.simple(Magicules.id("infusion")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<InfusionRecipe>> INFUSION_SERIALIZER =
            RECIPE_SERIALIZERS.register("infusion", InfusionRecipe.Serializer::new);

    private ModRegistries() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
    }
}
