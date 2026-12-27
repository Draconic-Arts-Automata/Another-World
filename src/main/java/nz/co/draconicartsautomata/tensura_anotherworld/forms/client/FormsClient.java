package nz.co.draconicartsautomata.tensura_anotherworld.forms.client;

import com.mojang.blaze3d.platform.InputConstants;
import nz.co.draconicartsautomata.esicore.client.CharacterTabs;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.FormDef;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.network.FormPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.people.People;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Client side of Forms: the human-form key, the Form tab of the Character screen, the awakened forms' looks on players
 * ({@link FormLookLayer}) and their auras ({@link AuraParticle}), and drawing a creature as its form's entity - a stand-in entity per
 * creature, posed like it every frame (rotation, walk animation, swing, crouch, held items, armour), and in first person that body's own arm ({@link OwnArm}) - so animated models
 * walk and swing with the body they replace.
 */
public final class FormsClient {
    private static final KeyMapping HUMAN = new KeyMapping("key.tensura_anotherworld.human", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.forms");   // unbound: the Form page has the button (few keys)
    /** Stand-ins by the id of the creature they're drawn for. */
    private static final Map<Integer, LivingEntity> STAND_INS = new HashMap<>();
    private static boolean drawing;

    /** The human / true form key (unbound unless the player binds it), for the Form page's hint. */
    public static KeyMapping humanKey() {
        return HUMAN;
    }

    public FormsClient(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(HUMAN));
        modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
            for (PlayerSkin.Model skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new FormLookLayer<>(renderer, event.getContext().getResourceManager()));
            }
            people(event, nz.co.draconicartsautomata.nations.people.People.PERSON.get());
            People.KINDS.values().forEach(kind -> people(event, kind.get()));
        });
        modBus.addListener((RegisterParticleProvidersEvent event) -> {
            event.registerSpriteSet(Forms.DEMON_AURA.get(), sprites -> new AuraParticle.Provider(sprites, false));
            event.registerSpriteSet(Forms.HERO_AURA.get(), sprites -> new AuraParticle.Provider(sprites, true));
        });
        CharacterTabs.register(Forms.MOD_ID + ":form", 20, FormTab::new);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            while (HUMAN.consumeClick()) PacketDistributor.sendToServer(new FormPayloads.ToggleHuman());
            auras();
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            FormPayloads.SHOWN.clear();
            STAND_INS.clear();
            FormLookLayer.forget();
        });
        NeoForge.EVENT_BUS.addListener(FormsClient::onRenderLiving);
        NeoForge.EVENT_BUS.addListener(FormsClient::onRenderArm);
    }

    /** The people of a race wear its look as players do. */
    private static <T extends PersonEntity> void people(EntityRenderersEvent.AddLayers event, EntityType<T> type) {
        if (event.getRenderer(type) instanceof LivingEntityRenderer<?, ?> renderer && renderer.getModel() instanceof PlayerModel<?>) {
            @SuppressWarnings("unchecked")
            LivingEntityRenderer<T, PlayerModel<T>> person = (LivingEntityRenderer<T, PlayerModel<T>>) renderer;
            person.addLayer(new FormLookLayer<>(person, event.getContext().getResourceManager()));
        }
    }

    private static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (drawing) return;
        LivingEntity body = event.getEntity();
        String form = FormPayloads.SHOWN.get(body.getId());
        if (form == null) return;
        Optional<String> entityId = Forms.form(form).flatMap(FormDef::entity);
        if (entityId.isEmpty()) return;    // player model: the size alone changes
        LivingEntity standIn = standIn(body, entityId.get());
        if (standIn == null) return;
        pose(standIn, body);
        event.setCanceled(true);
        @SuppressWarnings("unchecked")
        EntityRenderer<LivingEntity> renderer = (EntityRenderer<LivingEntity>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(standIn);
        float yaw = Mth.lerp(event.getPartialTick(), body.yRotO, body.getYRot());
        drawing = true;
        try {
            renderer.render(standIn, yaw, event.getPartialTick(), event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
        } finally {
            drawing = false;
        }
    }

    /** Your own bare hand: that of the body you are drawn as (nothing for a body without arms, unless its form gives it a hand). */
    private static void onRenderArm(RenderArmEvent event) {
        Optional<FormDef> form = Optional.ofNullable(FormPayloads.SHOWN.get(event.getPlayer().getId())).flatMap(Forms::form);
        if (form.isEmpty() || form.get().entity().isEmpty()) return;
        LivingEntity standIn = standIn(event.getPlayer(), form.get().entity().get());
        if (standIn == null) return;
        event.setCanceled(true);
        OwnArm.render(standIn, form.get().hand(), event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), event.getArm());
    }

    /** Each tick, about one wisp every other tick drifts off every creature whose form has an aura (not your own in first person). */
    private static void auras() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        RandomSource random = mc.level.getRandom();
        for (Map.Entry<Integer, String> shown : FormPayloads.SHOWN.entrySet()) {
            Optional<String> aura = Forms.form(shown.getValue()).flatMap(FormDef::aura);
            if (aura.isEmpty() || random.nextFloat() > 0.5F) continue;
            Entity e = mc.level.getEntity(shown.getKey());
            if (e == null || e.isInvisible() || (e == mc.player && mc.options.getCameraType().isFirstPerson())) continue;
            ResourceLocation id = ResourceLocation.tryParse(aura.get());
            if (id == null || !(BuiltInRegistries.PARTICLE_TYPE.get(id) instanceof ParticleOptions particle)) continue;
            double w = e.getBbWidth() * 0.8;
            mc.level.addParticle(particle, e.getX() + (random.nextDouble() - 0.5) * w * 2, e.getY() + random.nextDouble() * e.getBbHeight(),
                    e.getZ() + (random.nextDouble() - 0.5) * w * 2, (random.nextDouble() - 0.5) * 0.01, 0.02 + random.nextDouble() * 0.03,
                    (random.nextDouble() - 0.5) * 0.01);
        }
    }

    private static LivingEntity standIn(LivingEntity body, String entityId) {
        LivingEntity cached = STAND_INS.get(body.getId());
        EntityType<?> type = EntityType.byString(entityId).orElse(null);
        if (type == null) return null;
        if (cached != null && cached.getType() == type && cached.level() == body.level()) return cached;
        Entity created = type.create(body.level());
        if (!(created instanceof LivingEntity living)) return null;
        STAND_INS.put(body.getId(), living);
        return living;
    }

    /** Copies everything the renderer and animation controllers read. */
    private static void pose(LivingEntity standIn, LivingEntity body) {
        standIn.setPosRaw(body.getX(), body.getY(), body.getZ());
        standIn.xo = body.xo;
        standIn.yo = body.yo;
        standIn.zo = body.zo;
        standIn.xOld = body.xOld;
        standIn.yOld = body.yOld;
        standIn.zOld = body.zOld;
        standIn.setYRot(body.getYRot());
        standIn.yRotO = body.yRotO;
        standIn.setXRot(body.getXRot());
        standIn.xRotO = body.xRotO;
        standIn.yBodyRot = body.yBodyRot;
        standIn.yBodyRotO = body.yBodyRotO;
        standIn.yHeadRot = body.yHeadRot;
        standIn.yHeadRotO = body.yHeadRotO;
        standIn.tickCount = body.tickCount;
        standIn.walkAnimation.speedOld = body.walkAnimation.speedOld;
        standIn.walkAnimation.speed = body.walkAnimation.speed;
        standIn.walkAnimation.position = body.walkAnimation.position;
        standIn.attackAnim = body.attackAnim;
        standIn.oAttackAnim = body.oAttackAnim;
        standIn.swinging = body.swinging;
        standIn.swingTime = body.swingTime;
        standIn.hurtTime = body.hurtTime;
        standIn.setOnGround(body.onGround());
        standIn.setDeltaMovement(body.getDeltaMovement());
        standIn.setPose(body.getPose());
        standIn.setShiftKeyDown(body.isShiftKeyDown());
        standIn.setSprinting(body.isSprinting());
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack worn = body.getItemBySlot(slot);
            if (standIn.getItemBySlot(slot) != worn) standIn.setItemSlot(slot, worn);
        }
    }
}
