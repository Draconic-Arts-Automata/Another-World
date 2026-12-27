package nz.co.draconicartsautomata.tensura_anotherworld.story;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.List;
import java.util.Map;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.Avarel;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.Hollow;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesItems;
import nz.co.draconicartsautomata.tensura_anotherworld.story.core.Script;
import nz.co.draconicartsautomata.tensura_anotherworld.story.entity.StoryPerson;
import nz.co.draconicartsautomata.tensura_anotherworld.story.item.NameLantern;
import nz.co.draconicartsautomata.tensura_anotherworld.story.network.StoryPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.story.world.StoryCommands;
import nz.co.draconicartsautomata.tensura_anotherworld.story.world.StoryState;
import nz.co.draconicartsautomata.tensura_anotherworld.story.world.Teller;
import nz.co.draconicartsautomata.tensura_anotherworld.story.world.VellPiece;
import nz.co.draconicartsautomata.tensura_anotherworld.story.world.VellStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The story: people who come to the player, talk, and lead from the first morning to the night the names go home. */
public final class Story {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Races.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Races.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Races.MOD_ID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Races.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Races.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<StoryPerson>> PERSON = ENTITIES.register("story_person",
            () -> EntityType.Builder.of(StoryPerson::new, MobCategory.MISC).sized(0.6F, 1.8F).clientTrackingRange(10).noSave().fireImmune()
                    .build(Races.MOD_ID + ":story_person"));
    public static final DeferredHolder<EntityType<?>, EntityType<Hollow>> HOLLOW = ENTITIES.register("hollow",
            () -> EntityType.Builder.of(Hollow::new, MobCategory.MONSTER).sized(0.6F, 1.9F).clientTrackingRange(8).noSave()
                    .build(Races.MOD_ID + ":hollow"));
    public static final DeferredHolder<EntityType<?>, EntityType<Avarel>> AVAREL = ENTITIES.register("avarel",
            () -> EntityType.Builder.of(Avarel::new, MobCategory.MONSTER).sized(0.8F, 2.6F).clientTrackingRange(10).noSave().fireImmune()
                    .build(Races.MOD_ID + ":avarel"));

    public static final DeferredItem<NameLantern> LANTERN = ITEMS.registerItem("name_lantern",
            p -> new NameLantern(p.stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<Item> REGISTER = ITEMS.registerSimpleItem("register_of_vell", new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<StoryState>> STATE = ATTACHMENTS.register("story",
            () -> AttachmentType.builder(() -> new StoryState()).serialize(StoryState.CODEC).copyOnDeath().build());
    public static final DeferredHolder<StructureType<?>, StructureType<VellStructure>> VELL = STRUCTURES.register("vell", () -> () -> VellStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> VELL_PIECE = PIECES.register("vell", () -> VellPiece::new);

    private static Script script = Script.EMPTY;

    public Story(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
        modBus.addListener(StoryPayloads::register);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(PERSON.get(), StoryPerson.attributes().build());
            e.put(HOLLOW.get(), Hollow.attributes().build());
            e.put(AVAREL.get(), Avarel.attributes().build());
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == RacesItems.TAB.getKey()) {
                items().forEach(e::accept);
            }
        });
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(new Loader()));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> StoryCommands.register(e.getDispatcher()));
        Teller.register(NeoForge.EVENT_BUS);
    }

    public static Script script() {
        return script;
    }

    /** What somebody in the story is called. */
    public static Component name(String who) {
        return Component.translatable("story." + Races.MOD_ID + ".who." + who);
    }

    public static List<Item> items() {
        return List.of(REGISTER.get(), LANTERN.get());
    }

    private static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new Gson(), "story");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
            JsonElement json = files.get(Races.id("story"));
            script = json == null ? Script.EMPTY : Script.read(json.getAsJsonObject());
        }
    }
}
