package nz.co.draconicartsautomata.tensura_anotherworld.hell.block;

import java.util.function.Supplier;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class HellBlocks {
   private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("tensura_anotherworld");
   private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("tensura_anotherworld");

   public static final DeferredBlock<Block> DEMON_ASH = block("demon_ash",
      () -> new Block(Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.6F).sound(SoundType.SOUL_SOIL)));
   public static final DeferredBlock<Block> DEMON_SLATE = block("demon_slate", () -> new Block(rock(MapColor.TERRACOTTA_BLACK, 2.0F).sound(SoundType.DEEPSLATE)));
   public static final DeferredBlock<ColoredFallingBlock> GILDED_SAND = block("gilded_sand",
      () -> new ColoredFallingBlock(new ColorRGBA(0xFFE2B33C), Properties.of().mapColor(MapColor.COLOR_YELLOW).instrument(NoteBlockInstrument.SNARE).strength(0.5F).sound(SoundType.SAND)));
   public static final DeferredBlock<Block> GILDED_ROCK = block("gilded_rock", () -> new Block(rock(MapColor.COLOR_YELLOW, 1.2F)));
   public static final DeferredBlock<Block> RAINSTONE = block("rainstone", () -> new Block(rock(MapColor.COLOR_BLUE, 1.6F).sound(SoundType.DEEPSLATE)));
   public static final DeferredBlock<Block> RAIN_SHINGLE = block("rain_shingle",
      () -> new Block(Properties.of().mapColor(MapColor.COLOR_BLUE).strength(0.6F).sound(SoundType.GRAVEL)));
   public static final DeferredBlock<RotatedPillarBlock> FLUTED_COLUMN = block("fluted_column", () -> new RotatedPillarBlock(rock(MapColor.QUARTZ, 1.5F).sound(SoundType.CALCITE)));
   public static final DeferredBlock<Block> PALACE_STONE = block("palace_stone", () -> new Block(rock(MapColor.QUARTZ, 2.0F).sound(SoundType.CALCITE)));
   public static final DeferredBlock<StairBlock> PALACE_STAIRS = block("palace_stone_stairs",
      () -> new StairBlock(PALACE_STONE.get().defaultBlockState(), rock(MapColor.QUARTZ, 2.0F).sound(SoundType.CALCITE)) { });
   public static final DeferredBlock<SlabBlock> PALACE_SLAB = block("palace_stone_slab", () -> new SlabBlock(rock(MapColor.QUARTZ, 2.0F).sound(SoundType.CALCITE)));
   public static final DeferredBlock<Block> PALACE_RELIEF = block("palace_relief", () -> new Block(rock(MapColor.QUARTZ, 2.0F).sound(SoundType.CALCITE)));
   public static final DeferredBlock<RotatedPillarBlock> THORNROOT = block("thornroot",
      () -> new RotatedPillarBlock(Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).strength(2.0F, 4.0F).sound(SoundType.MANGROVE_ROOTS)));
   public static final DeferredBlock<ThornBlock> THORN = block("thorn",
      () -> new ThornBlock(Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).noCollission().strength(0.4F).sound(SoundType.SWEET_BERRY_BUSH).pushReaction(PushReaction.DESTROY)));
   public static final DeferredBlock<Block> MIRE_MOSS = block("mire_moss",
      () -> new Block(Properties.of().mapColor(MapColor.WARPED_WART_BLOCK).strength(0.4F).lightLevel(s -> 7).sound(SoundType.MOSS)));
   public static final DeferredBlock<Block> ROT_CAP = block("rot_cap",
      () -> new Block(Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(0.5F).lightLevel(s -> 5).sound(SoundType.WART_BLOCK)));
   public static final DeferredBlock<LotusBlock> BLOOD_LOTUS = block("blood_lotus",
      () -> new LotusBlock(MobEffects.REGENERATION, 6.0F, Properties.of().mapColor(MapColor.COLOR_RED).noCollission().instabreak().lightLevel(s -> 3)
         .sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY)));
   public static final DeferredBlock<NihilityBlock> NIHILITY = BLOCKS.register("nihility",
      () -> new NihilityBlock(Properties.of().mapColor(MapColor.COLOR_BLACK).noCollission().strength(-1.0F, 3600000.0F).noLootTable()
         .lightLevel(s -> 3).pushReaction(PushReaction.BLOCK).sound(SoundType.SCULK)));
   public static final DeferredBlock<VeilBlock> VEIL = BLOCKS.register("veil",
      () -> new VeilBlock(Properties.of().mapColor(MapColor.COLOR_BLACK).forceSolidOff().replaceable().strength(-1.0F, 3600000.0F).noLootTable()
         .noTerrainParticles().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).pushReaction(PushReaction.DESTROY)));

   private HellBlocks() {
   }

   private static Properties rock(MapColor color, float hardness) {
      return Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(hardness, 6.0F);
   }

   private static <T extends Block> DeferredBlock<T> block(String name, Supplier<T> made) {
      DeferredBlock<T> block = BLOCKS.register(name, made);
      ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
      return block;
   }

   public static void register(IEventBus modBus) {
      BLOCKS.register(modBus);
      ITEMS.register(modBus);
      DeferredRegister<net.minecraft.world.item.CreativeModeTab> tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "tensura_anotherworld");
      tabs.register("hell", () -> net.minecraft.world.item.CreativeModeTab.builder()
         .title(net.minecraft.network.chat.Component.translatable("itemGroup.tensura_anotherworld.hell"))
         .icon(() -> BLOOD_LOTUS.toStack())
         .displayItems((params, out) -> ITEMS.getEntries().forEach(e -> out.accept(e.get())))
         .withTabsBefore(Hell.id("main"))
         .build());
      tabs.register(modBus);
   }
}
