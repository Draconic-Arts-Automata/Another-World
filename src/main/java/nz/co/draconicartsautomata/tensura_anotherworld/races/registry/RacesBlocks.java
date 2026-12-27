package nz.co.draconicartsautomata.tensura_anotherworld.races.registry;

import java.util.Optional;
import java.util.Set;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.block.AltarBlock;
import nz.co.draconicartsautomata.tensura_anotherworld.races.block.AltarBlockEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.block.DragonCradleBlock;
import nz.co.draconicartsautomata.tensura_anotherworld.races.block.DragonCradleBlockEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.block.SpiritGateBlock;
import nz.co.draconicartsautomata.tensura_anotherworld.races.block.TrialBlock;
import nz.co.draconicartsautomata.tensura_anotherworld.races.block.TrialBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocks: the Spirit World's rock and spirit stone, the Dryas tree, the gate, altars and shrines. */
public final class RacesBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Races.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Races.MOD_ID);

    public static final ResourceKey<ConfiguredFeature<?, ?>> DRYAS_TREE = ResourceKey.create(Registries.CONFIGURED_FEATURE, Races.id("dryas_tree"));
    private static final TreeGrower DRYAS = new TreeGrower("races_dryas", Optional.empty(), Optional.of(DRYAS_TREE), Optional.empty());

    /** The Spirit World's land: pale, faintly glowing stone. */
    public static final DeferredBlock<Block> SPIRIT_ROCK = BLOCKS.register("spirit_rock", () -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.QUARTZ).strength(1.5F, 6.0F).requiresCorrectToolForDrops().lightLevel(s -> 3).sound(SoundType.CALCITE)));
    public static final DeferredBlock<Block> SPIRIT_STONE_ORE = BLOCKS.register("spirit_stone_ore", () -> new DropExperienceBlock(UniformInt.of(2, 5),
            BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).mapColor(MapColor.QUARTZ).strength(3.0F, 3.0F).lightLevel(s -> 7).sound(SoundType.AMETHYST)));
    public static final DeferredBlock<RotatedPillarBlock> DRYAS_LOG = BLOCKS.register("dryas_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BIRCH_LOG).mapColor(MapColor.COLOR_LIGHT_GREEN).lightLevel(s -> 2)));
    public static final DeferredBlock<LeavesBlock> DRYAS_LEAVES = BLOCKS.register("dryas_leaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.FLOWERING_AZALEA_LEAVES).lightLevel(s -> 4)));
    public static final DeferredBlock<SaplingBlock> DRYAS_SAPLING = BLOCKS.register("dryas_sapling",
            () -> new SaplingBlock(DRYAS, BlockBehaviour.Properties.ofFullCopy(Blocks.BIRCH_SAPLING)));
    /** The Dwelling of the Elementals' gate (and the way back from the Spirit World): not mined, not moved. */
    public static final DeferredBlock<SpiritGateBlock> SPIRIT_GATE = BLOCKS.register("spirit_gate", () -> new SpiritGateBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.DIAMOND).strength(-1.0F, 3600000.0F).noLootTable().lightLevel(s -> 15).sound(SoundType.AMETHYST)));
    /** An elemental lord's altar in the Spirit World: the lord of its region comes to whoever approaches. */
    public static final DeferredBlock<AltarBlock> LORD_ALTAR = BLOCKS.register("lord_altar", () -> new AltarBlock(true, BlockBehaviour.Properties.of()
            .mapColor(MapColor.QUARTZ).strength(-1.0F, 3600000.0F).noLootTable().lightLevel(s -> 12).sound(SoundType.AMETHYST)));
    /** An elemental shrine in the overworld: elementals of its element gather there. */
    public static final DeferredBlock<AltarBlock> ELEMENTAL_SHRINE = BLOCKS.register("elemental_shrine", () -> new AltarBlock(false, BlockBehaviour.Properties.of()
            .mapColor(MapColor.QUARTZ).strength(4.0F, 1200.0F).requiresCorrectToolForDrops().lightLevel(s -> 10).sound(SoundType.AMETHYST)));

    /** The stone of an element trial in the Spirit World. */
    public static final DeferredBlock<TrialBlock> ELEMENT_TRIAL = BLOCKS.register("element_trial", () -> new TrialBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.QUARTZ).strength(-1.0F, 3600000.0F).noLootTable().lightLevel(s -> 12).sound(SoundType.AMETHYST)));

    /** Where a True Dragon sleeps, and its egg lies once it was beaten. */
    public static final DeferredBlock<DragonCradleBlock> DRAGON_CRADLE = BLOCKS.register("dragon_cradle", () -> new DragonCradleBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().lightLevel(s -> s.getValue(DragonCradleBlock.EGG) ? 12 : 4).sound(SoundType.COPPER)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DragonCradleBlockEntity>> CRADLE = BLOCK_ENTITIES.register("dragon_cradle",
            () -> new BlockEntityType<>(DragonCradleBlockEntity::new, Set.of(DRAGON_CRADLE.get()), null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrialBlockEntity>> TRIAL = BLOCK_ENTITIES.register("trial",
            () -> new BlockEntityType<>(TrialBlockEntity::new, Set.of(ELEMENT_TRIAL.get()), null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AltarBlockEntity>> ALTAR = BLOCK_ENTITIES.register("altar",
            () -> new BlockEntityType<>(AltarBlockEntity::new, Set.of(LORD_ALTAR.get(), ELEMENTAL_SHRINE.get()), null));

    private RacesBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
