package nz.co.draconicartsautomata.tensura_anotherworld.forms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.FormDef;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.network.FormPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.races.client.JsonModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * A form's {@code look} drawn over a player's or a person's own model (they're still themselves): the sculpted parts from
 * {@code geometry/look/<look>.json}, each root bone following the player part it's named for, the rest posed here -
 * {@code wing_right}/{@code wing_left} (+ {@code _tip}) folded down the back at rest, spread and beating in flight;
 * {@code tail} swaying; {@code halo} floating and swaying. Glowing texels ({@code <look>_glow.png}) are drawn full-bright. The previews
 * ({@code scripts/forms/looks.py}) are drawn from this code's own output (FormLookDumpTest).
 */
public class FormLookLayer<T extends LivingEntity> extends RenderLayer<T, PlayerModel<T>> {
    private static final List<String> PARTS = List.of("head", "body", "right_arm", "left_arm", "right_leg", "left_leg");
    /** Wing spread per creature id: the current spread (0 folded .. 1 flying) and the age it was worked out at. */
    private static final Map<Integer, float[]> SPREAD = new HashMap<>();

    private record Look(ModelPart root, ResourceLocation texture, ResourceLocation glow, boolean translucent) {
    }

    private final ResourceManager resources;
    private final Map<String, Optional<Look>> looks = new HashMap<>();

    public FormLookLayer(RenderLayerParent<T, PlayerModel<T>> parent, ResourceManager resources) {
        super(parent);
        this.resources = resources;
    }

    static void forget() {
        SPREAD.clear();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T player, float limbSwing, float amount,
                       float partialTick, float age, float headYaw, float headPitch) {
        String form = FormPayloads.SHOWN.get(player.getId());
        if (form == null || player.isInvisible()) return;
        Optional<Look> found = Forms.form(form).flatMap(FormDef::look).flatMap(this::look);
        if (found.isEmpty()) return;
        Look look = found.get();
        PlayerModel<T> model = getParentModel();
        for (String name : PARTS) {
            if (look.root().hasChild(name)) look.root().getChild(name).copyFrom(part(model, name));
        }
        pose(look.root(), spread(player, age), age);
        RenderType type = look.translucent() ? RenderType.entityTranslucent(look.texture()) : RenderType.entityCutoutNoCull(look.texture());
        look.root().render(pose, buffers.getBuffer(type), light, LivingEntityRenderer.getOverlayCoords(player, 0.0F));
        if (look.glow() != null) look.root().render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(look.glow())), 0xF000F0, OverlayTexture.NO_OVERLAY);
    }

    private Optional<Look> look(String id) {
        return looks.computeIfAbsent(id, key -> {
            ResourceLocation rl = ResourceLocation.tryParse(key);
            if (rl == null) return Optional.empty();
            JsonModel.Baked baked = JsonModel.load(resources, "look/" + rl.getPath());
            ResourceLocation glow = ResourceLocation.fromNamespaceAndPath(rl.getNamespace(), "textures/entity/look/" + rl.getPath() + "_glow.png");
            return Optional.of(new Look(baked.root(), ResourceLocation.fromNamespaceAndPath(rl.getNamespace(), "textures/entity/look/" + rl.getPath() + ".png"),
                    resources.getResource(glow).isPresent() ? glow : null, baked.translucent()));
        });
    }

    private static ModelPart part(PlayerModel<?> model, String name) {
        return switch (name) {
            case "head" -> model.head;
            case "body" -> model.body;
            case "right_arm" -> model.rightArm;
            case "left_arm" -> model.leftArm;
            case "right_leg" -> model.rightLeg;
            default -> model.leftLeg;
        };
    }

    /** Wings open while flying (or in any fall longer than a jump) and fold again on landing, over about half a second. */
    private static float spread(LivingEntity e, float age) {
        float[] s = SPREAD.computeIfAbsent(e.getId(), id -> new float[]{0, age, age});
        if (e.onGround() || e.isInWater() || e.onClimbable() || e.isPassenger()) s[2] = age;
        // only its own client knows that a player flies; the others see it stay in the air
        boolean flying = e.isFallFlying() || e instanceof Player p && p.getAbilities().flying || age - s[2] > 16;
        float target = flying ? 1.0F : 0.0F;
        float step = Mth.clamp(age - s[1], 0.0F, 5.0F) * 0.12F;
        s[0] = s[0] < target ? Math.min(target, s[0] + step) : Math.max(target, s[0] - step);
        s[1] = age;
        return s[0];
    }

    /** Poses a look's bones (its root bones already following the player's parts); also drives the previews (FormLookDumpTest). */
    static void pose(ModelPart root, float spread, float age) {
        float beat = Mth.sin(age * 0.45F), lag = Mth.sin(age * 0.45F - 0.9F), breathe = Mth.sin(age * 0.06F) * 0.03F;
        if (root.hasChild("body")) {
            ModelPart body = root.getChild("body");
            if (body.hasChild("tail")) {
                ModelPart tail = body.getChild("tail");
                tail.resetPose();
                tail.xRot = spread * 0.5F + Mth.sin(age * 0.07F) * 0.04F;
                tail.yRot = Mth.sin(age * 0.1F) * 0.15F;
            }
            // folded flat down the back, one either side of the spine: the wrists up by the shoulders, the fingers hanging down
            float[] inner = {Mth.lerp(spread, 0.1F, -0.05F), Mth.lerp(spread, 0.45F, 0.25F), Mth.lerp(spread, 0.75F + breathe, beat * 0.55F)};
            float[] tip = {Mth.lerp(spread, 0.05F, 0.0F), Mth.lerp(spread, 0.35F, lag * 0.08F), Mth.lerp(spread, -2.0F, lag * 0.15F)};
            for (String side : new String[]{"right", "left"}) {
                if (!body.hasChild("wing_" + side)) continue;
                float m = side.equals("right") ? 1.0F : -1.0F;
                ModelPart wing = body.getChild("wing_" + side);
                turn(wing, inner, m);
                if (wing.hasChild("wing_" + side + "_tip")) turn(wing.getChild("wing_" + side + "_tip"), tip, m);
            }
        }
        if (root.hasChild("head") && root.getChild("head").hasChild("halo")) {
            ModelPart halo = root.getChild("head").getChild("halo");
            halo.resetPose();
            halo.y += Mth.sin(age * 0.08F) * 0.4F;
            halo.xRot = -0.45F + Mth.sin(age * 0.05F) * 0.04F;
            halo.zRot = Mth.sin(age * 0.037F) * 0.04F;
        }
    }

    /** A wing bone turned by (x, y, z) radians; the left wing mirrors the right ({@code m} -1). */
    private static void turn(ModelPart part, float[] r, float m) {
        part.resetPose();
        part.xRot = r[0];
        part.yRot = r[1] * m;
        part.zRot = r[2] * m;
    }
}
