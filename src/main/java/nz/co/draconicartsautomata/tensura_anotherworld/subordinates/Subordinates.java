package nz.co.draconicartsautomata.tensura_anotherworld.subordinates;

import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.command.SubordinatesCommands;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.CreatureRace;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.SubordinatePayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Appetite;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Duties;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Gifts;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.SkillUse;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tally;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;

/**
 * Subordinates ({@code docs/design/10-skills.md}, "Subordinate skills"; replaces Tensura: Better Subordinates, no
 * dependency on it). Mostly learning, not teaching: a subordinate grows into common and extra skills by what it does
 * (growth stats tallied on it, per race line), gets some of its master's skills through Food Chain or as a costly gift ({@link Gifts}), and keeps Tensura's
 * own gains (evolution, naming...). Its screen (sneak-right-click) shows its skills, presets and growth; it uses the
 * skills of its active preset in a fight and feeds itself when hungry (from what it carries, else at a nation food
 * building); the Subordinates tab of the Character screen lists them all, and Thought Communication switches their presets and
 * sends them to follow, stay, guard or patrol.
 */
public final class Subordinates {
    public static final String MOD_ID = "tensura_anotherworld";

    /** Races of creatures that have none of their own, from {@code data/<ns>/subordinates/creature/*.json}. */
    public static final DataRegistry<CreatureRace> CREATURES =
            new DataRegistry<>(MOD_ID, "subordinates/creature", "creature race", CreatureRace.CODEC);

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);
    /** A subordinate's growth stats. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Tally>> TALLY = ATTACHMENTS.register("subordinate_tally",
            () -> AttachmentType.builder(Tally::new).serialize(Tally.CODEC).build());
    /** A subordinate's appetite: when it last ate, and what. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Appetite.State>> APPETITE = ATTACHMENTS.register("subordinate_appetite",
            () -> AttachmentType.builder(() -> Appetite.State.NEW).serialize(Appetite.State.CODEC).build());
    /** Where it stands guard or patrols. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Duties.Post>> POST = ATTACHMENTS.register("subordinate_post",
            () -> AttachmentType.builder(() -> Duties.Post.NONE).serialize(Duties.Post.CODEC).build());

    /** The skills its master gave a subordinate; when each gift a player gave stops weighing on them. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<String>>> GIFTS = ATTACHMENTS.register("subordinate_gifts",
            () -> AttachmentType.<List<String>>builder(() -> List.of()).serialize(Gifts.GIVEN).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<Long>>> GIFT_WEIGHT = ATTACHMENTS.register("gift_weight",
            () -> AttachmentType.<List<Long>>builder(() -> List.of()).serialize(Gifts.WEIGHT).copyOnDeath().build());

    public static final TagKey<EntityType<?>> SLIMES = entityTag("slimes");
    public static final TagKey<EntityType<?>> SPIDERS = entityTag("spiders");
    public static final TagKey<EntityType<?>> INSECTS = entityTag("insects");
    public static final TagKey<EntityType<?>> CENTIPEDES = entityTag("centipedes");
    public static final TagKey<EntityType<?>> ORC_LORDS = entityTag("orc_lords");
    public static final TagKey<EntityType<?>> CHARYBDIS = entityTag("charybdis");
    public static final TagKey<EntityType<?>> MAGIC_USERS = entityTag("magic_users");
    /** Blows that eat (predation, devouring) and that drain health; fire blows. */
    public static final TagKey<DamageType> EATING = TagKey.create(Registries.DAMAGE_TYPE, id("subordinates/eating"));
    public static final TagKey<DamageType> DRAINING = TagKey.create(Registries.DAMAGE_TYPE, id("subordinates/draining"));
    public static final TagKey<DamageType> FIRE = TagKey.create(Registries.DAMAGE_TYPE, id("subordinates/fire"));
    public static final TagKey<Item> CHARYBDIS_MEAT = TagKey.create(Registries.ITEM, id("subordinates/charybdis_meat"));

    public Subordinates(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SubordinatesConfig.SPEC, "tensura_anotherworld-subordinates-server.toml");
        ATTACHMENTS.register(modBus);
        CREATURES.listen();
        modBus.addListener(SubordinatePayloads::register);
        NeoForge.EVENT_BUS.addListener(Tracking::onEntityTick);
        NeoForge.EVENT_BUS.addListener(Tracking::onDeath);
        NeoForge.EVENT_BUS.addListener(Tracking::onDamage);
        NeoForge.EVENT_BUS.addListener(Tracking::onCrafted);
        NeoForge.EVENT_BUS.addListener(Tracking::onSmelted);
        NeoForge.EVENT_BUS.addListener(Tracking::onInteract);
        NeoForge.EVENT_BUS.addListener(SkillUse::onServerTick);
        NeoForge.EVENT_BUS.addListener(Gifts::onPlayerTick);
        TensuraBridge.onMagicCast(Tracking::onMagicCast);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> SubordinatesCommands.register(event.getDispatcher()));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static TagKey<EntityType<?>> entityTag(String name) {
        return TagKey.create(Registries.ENTITY_TYPE, id("subordinates/" + name));
    }
}
