package nz.co.draconicartsautomata.tensura_anotherworld.forms;

import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.esicore.mobility.Mobility;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.command.FormCommands;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.FormDef;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.FormRules;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.ShiftDef;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.item.PolymorphScrollItem;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.network.FormPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.FormState;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.FormTicker;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.Polymorph;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Forms ({@code docs/design/07-forms.md}): a creature's body follows its race, its human-form choice, its active
 * transformation, a shift of ours (the Demon Lord form) and any shape forced on it (polymorph scrolls, the Curse of
 * Shapes). The server decides the form, its size and what the body physically does; clients draw the form's entity in
 * the body's place.
 */
public final class Forms {
    public static final String MOD_ID = "tensura_anotherworld";

    /** Bodies, from {@code data/<ns>/forms/form/*.json}; synced, since clients draw them. */
    public static final DataRegistry<FormDef> FORMS = new DataRegistry<>(MOD_ID, "forms/form", "form", FormDef.CODEC);
    public static final DataRegistry<FormRules.RaceForm> RACES =
            new DataRegistry<>(MOD_ID, "forms/race", "race form", FormRules.RaceForm.CODEC);
    public static final DataRegistry<FormRules.TransformForm> TRANSFORMS =
            new DataRegistry<>(MOD_ID, "forms/transformation", "transformation form", FormRules.TransformForm.CODEC);
    /** Our own transformations, from {@code data/<ns>/forms/shift/*.json}. */
    public static final DataRegistry<ShiftDef> SHIFTS = new DataRegistry<>(MOD_ID, "forms/shift", "shift", ShiftDef.CODEC);

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredItem<Item> POLYMORPH_SCROLL = ITEMS.registerItem("scroll_of_polymorph", PolymorphScrollItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, MOD_ID);
    /** Auras of the awakened forms (a form's {@code aura}): the Demon Lord's dark magicule wisps, the Hero's motes of light. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DEMON_AURA = PARTICLES.register("demon_aura", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> HERO_AURA = PARTICLES.register("hero_aura", () -> new SimpleParticleType(false));

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);
    /** Form state; players keep it through death (their human-form choice; {@link FormTicker#onClone} drops the rest). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<FormState>> STATE = ATTACHMENTS.register("state",
            () -> AttachmentType.builder(() -> FormState.NONE).serialize(FormState.CODEC).copyOnDeath().build());

    public Forms(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        ITEMS.register(modBus);
        PARTICLES.register(modBus);
        Polymorph.registerRules();
        FORMS.listen().sync();
        RACES.listen();
        TRANSFORMS.listen();
        SHIFTS.listen();
        // a winged body flies: mods that move creatures (a nation's workers) count it
        Mobility.declare(Forms::declared);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) event.accept(POLYMORPH_SCROLL);
        });
        modBus.addListener(FormPayloads::register);
        NeoForge.EVENT_BUS.addListener(FormTicker::onEntityTick);
        NeoForge.EVENT_BUS.addListener(FormTicker::onStartTracking);
        NeoForge.EVENT_BUS.addListener(FormTicker::onClone);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, PolymorphScrollItem::onInteract);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> FormCommands.register(event.getDispatcher()));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static Optional<FormDef> form(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Optional.empty() : FORMS.get(rl);
    }

    private static Set<Mobility.Kind> declared(LivingEntity e) {
        if (!e.hasData(STATE)) return Set.of();
        boolean wings = e.getData(STATE).current().flatMap(Forms::form).map(d -> d.can(FormDef.Ability.FLY)).orElse(false);
        return wings ? EnumSet.of(Mobility.Kind.FLY) : Set.of();
    }
}
