package nz.co.draconicartsautomata.tensura_anotherworld.people;

import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.nations.Nations;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.people.command.OtherworlderCommands;
import nz.co.draconicartsautomata.tensura_anotherworld.people.core.OtherworlderGift;
import nz.co.draconicartsautomata.tensura_anotherworld.people.tensura.TensuraPeople;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.Otherworlders;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.RacePerson;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HamletStructure;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HousePiece;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * SlimePack's people ({@code docs/design/12-people.md}) on the nations framework's people ({@code nations:person}):
 * Tensura bodies for their races ({@link TensuraPeople}), otherworlder children ({@link Otherworlders}), hamlets of the
 * races in the world, the races' data, and the aliases that load what older worlds saved under this mod's ids.
 */
public final class People {
    public static final String MOD_ID = "tensura_anotherworld";

    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, MOD_ID);
    /** A small settlement of one race ({@code data/tensura_anotherworld/worldgen/structure/hamlet_*.json}). */
    public static final DeferredHolder<StructureType<?>, StructureType<HamletStructure>> HAMLET = STRUCTURES.register("hamlet", () -> () -> HamletStructure.CODEC);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, MOD_ID);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> HOUSE_PIECE = PIECES.register("house",
            () -> HousePiece::new);

    /** What a saved otherworlder child may wake to when grown, from {@code data/<ns>/people/otherworlder_gift/*.json}. */
    public static final DataRegistry<OtherworlderGift> GIFTS = new DataRegistry<>(MOD_ID, "people/otherworlder_gift", "otherworlder gift", OtherworlderGift.CODEC);

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    /** Persons always of one people, by its race ({@link RacePerson}): what its rival settlements and tavern guests are made of. */
    public static final Map<String, DeferredHolder<EntityType<?>, EntityType<RacePerson>>> KINDS = Stream.of("elf", "beastfolk", "ogre")
            .collect(Collectors.toMap(k -> k, k -> ENTITIES.register(k, () -> EntityType.Builder.of(RacePerson::new, MobCategory.CREATURE).sized(0.6F, 1.8F)
                    .eyeHeight(1.62F).clientTrackingRange(10).build(MOD_ID + ":" + k)), (a, b) -> a, LinkedHashMap::new));

    public People(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, PeopleConfig.SPEC, "tensura_anotherworld-people-server.toml");
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
        ENTITIES.register(modBus);
        GIFTS.listen();
        modBus.addListener((EntityAttributeCreationEvent e) -> KINDS.values().forEach(k -> e.put(k.get(), PersonEntity.attributes().build())));
        Nations.people(new TensuraPeople());
        alias(BuiltInRegistries.ENTITY_TYPE, "person");
        alias(BuiltInRegistries.ITEM, "ring");
        NeoForge.EVENT_BUS.addListener(Otherworlders::onEntityTick);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> OtherworlderCommands.register(e.getDispatcher()));
    }

    /** People moved to the framework: {@code tensura_anotherworld:<id>} saved in older worlds loads as {@code nations:<id>}. */
    private static void alias(Registry<?> registry, String id) {
        registry.addAlias(id(id), ResourceLocation.fromNamespaceAndPath(Nations.MOD_ID, id));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
