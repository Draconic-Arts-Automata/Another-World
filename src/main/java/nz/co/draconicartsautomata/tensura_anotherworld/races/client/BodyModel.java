package nz.co.draconicartsautomata.tensura_anotherworld.races.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/**
 * Any of our creatures' sculpted models ({@link JsonModel}), animated by what its parts are called: {@code head} looks,
 * {@code right_arm} / {@code left_arm} swing (and strike), {@code right_arm_low} / {@code left_arm_low} (an ant's second
 * pair) swing against them, {@code right_leg} / {@code left_leg} walk, {@code leg_*} (an insect's six) scuttle,
 * {@code wing_*} flap, {@code antenna_*} twitch, {@code tail} sways, {@code shards} orbit and {@code body} floats for a
 * creature that flies. A part missing from the geometry is simply not animated (parts are found at the top or under
 * {@code body} / {@code head}). The rest pose is the sculpt's own.
 */
public class BodyModel<T extends LivingEntity> extends EntityModel<T> implements ArmedModel {
    /** A human's parts as armour and held things are made for them: each part's box from its own joint (as bodykit's HUMAN). */
    static final Map<String, float[]> HUMAN = Map.of(
            "head", new float[]{-4, -8, -4, 4, 0, 4},
            "body", new float[]{-4, 0, -2, 4, 12, 2},
            "right_arm", new float[]{-3, -2, -2, 1, 10, 2},
            "left_arm", new float[]{-1, -2, -2, 3, 10, 2},
            "right_leg", new float[]{-2, 0, -2, 2, 12, 2},
            "left_leg", new float[]{-2, 0, -2, 2, 12, 2});
    private final ModelPart root;
    private final Map<String, ModelPart> parts = new HashMap<>();
    /** Each part with the parts it hangs from, outermost first. */
    private final Map<String, List<ModelPart>> chains = new HashMap<>();
    private final Map<String, float[]> armor;
    private final boolean floating;
    /** Great wings, swept back unless in the air. */
    private boolean sweeps;
    /** How far such wings are swept back, 0 to 1, and the age it was worked out at. */
    private static final Map<LivingEntity, float[]> SWEEP = new WeakHashMap<>();

    public BodyModel(JsonModel.Baked baked, boolean floating, Function<ResourceLocation, RenderType> renderType) {
        super(renderType);
        this.root = baked.root();
        this.armor = baked.armor();
        this.floating = floating;
        collect(root);
    }

    /** Its wings are swept back while it stands, and beat in the air. */
    void sweepWings() {
        sweeps = true;
    }

    private void collect(ModelPart part) {
        for (String name : new String[]{"head", "body", "right_arm", "left_arm", "right_leg", "left_leg", "tail", "shards", "crown",
                "wing_right", "wing_left", "wing_right_low", "wing_left_low", "right_arm_low", "left_arm_low", "antenna_right", "antenna_left", "leg_1", "leg_2", "leg_3", "leg_4", "leg_5", "leg_6"}) {
            List<ModelPart> found = find(part, name);
            if (found.isEmpty()) continue;
            parts.put(name, found.getLast());
            chains.put(name, found);
        }
    }

    private static List<ModelPart> find(ModelPart part, String name) {
        if (part.hasChild(name)) return List.of(part.getChild(name));
        for (String child : new String[]{"body", "head"}) {
            if (part.hasChild(child)) {
                List<ModelPart> found = new ArrayList<>(find(part.getChild(child), name));
                if (found.isEmpty()) continue;
                found.addFirst(part.getChild(child));
                return found;
            }
        }
        return List.of();
    }

    public ModelPart part(String name) {
        return parts.get(name);
    }

    /** A part and those it hangs from, outermost first (only their joints matter: a body never turns itself). */
    List<ModelPart> chain(String name) {
        return chains.get(name);
    }

    /** Where worn armour sits: a human's part -> its box on this body, from the bone's joint; empty if it wears none. */
    Map<String, float[]> armor() {
        return armor;
    }

    /** From the ground to the top of its head (without horns and the like), in model pixels. */
    float standing() {
        float top = armor.get("head")[1];
        for (ModelPart p : chain("head")) top += p.y;
        return 24 - top;
    }

    private static String arm(HumanoidArm side) {
        return side == HumanoidArm.RIGHT ? "right_arm" : "left_arm";
    }

    /** The hand's size to a human's. */
    private static float handSize(float[] arm) {
        return (arm[4] - arm[1]) / 12;
    }

    @Override
    public void translateToHand(HumanoidArm side, PoseStack pose) {
        float[] fit = armor.get(arm(side)), cut = HUMAN.get(arm(side));
        if (fit == null) return;
        for (ModelPart p : chain(arm(side))) p.translateAndRotate(pose);
        float size = handSize(fit);
        pose.translate((fit[0] + fit[3]) / 32, fit[4] / 16, (fit[2] + fit[5]) / 32);
        pose.scale(size, size, size);
        pose.translate(-(cut[0] + cut[3]) / 32, -cut[4] / 16, -(cut[2] + cut[5]) / 32);
    }

    /** Draws one arm where a player's own is seen in first person, a human's length; false if this body has none. */
    public boolean renderOwnArm(PoseStack pose, VertexConsumer buffer, int light, HumanoidArm side) {
        float[] fit = armor.get(arm(side)), cut = HUMAN.get(arm(side));
        if (fit == null) return false;
        float size = 1 / handSize(fit);
        ModelPart part = parts.get(arm(side));
        part.resetPose();
        PartPose rest = part.storePose();
        part.loadPose(PartPose.ZERO);
        pose.pushPose();
        pose.translate(((side == HumanoidArm.RIGHT ? -5 : 5) + (cut[0] + cut[3]) / 2) / 16, (2 + cut[4]) / 16, 0);
        pose.scale(size, size, size);
        pose.translate(-(fit[0] + fit[3]) / 32, -fit[4] / 16, -(fit[2] + fit[5]) / 32);
        part.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        part.loadPose(rest);
        return true;
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = parts.get("head");
        if (head != null) {
            head.yRot += headYaw * Mth.DEG_TO_RAD;
            head.xRot += headPitch * Mth.DEG_TO_RAD;
        }
        float swing = Mth.cos(limbSwing * 0.6662F), against = Mth.cos(limbSwing * 0.6662F + Mth.PI);
        rotate("right_arm", against * amount, 0, Mth.cos(age * 0.09F) * 0.05F + 0.05F);
        rotate("left_arm", swing * amount, 0, -Mth.cos(age * 0.09F) * 0.05F - 0.05F);
        if (attackTime > 0 && parts.containsKey("right_arm")) {
            float a = Mth.sin(Mth.sqrt(attackTime) * Mth.PI);
            parts.get("right_arm").xRot -= a * 1.4F;
        }
        rotate("right_arm_low", swing * amount * 0.6F, 0, 0.04F);
        rotate("left_arm_low", against * amount * 0.6F, 0, -0.04F);
        rotate("right_leg", swing * 1.4F * amount, 0, 0);
        rotate("left_leg", against * 1.4F * amount, 0, 0);
        for (int i = 1; i <= 6; i++) {
            float phase = (i % 2 == 0 ? swing : against) * 0.6F * amount;
            rotate("leg_" + i, 0, phase, 0);
        }
        float flap = Mth.sin(age * (floating ? 1.6F : 0.6F)) * (floating ? 0.45F : 0.15F);
        rotate("wing_right", 0, -flap, 0);
        rotate("wing_left", 0, flap, 0);
        rotate("wing_right_low", 0, -flap * 0.8F, 0);
        rotate("wing_left_low", 0, flap * 0.8F, 0);
        if (sweeps) {
            float[] s = SWEEP.computeIfAbsent(entity, e -> new float[]{1, age});
            float step = Mth.clamp(age - s[1], 0, 5) * 0.12F;
            s[0] = Mth.clamp(s[0] + (entity.onGround() || entity.isInWater() ? step : -step), 0, 1);
            s[1] = age;
            float sweep = s[0] * 1.1F + (1 - s[0]) * Mth.sin(age * 0.4F) * 0.4F;
            rotate("wing_right", 0, sweep, 0);
            rotate("wing_left", 0, -sweep, 0);
        }
        rotate("tail", 0, Mth.sin(age * 0.1F) * 0.3F, 0);
        rotate("antenna_right", Mth.sin(age * 0.13F) * 0.08F, 0, Mth.sin(age * 0.07F) * 0.06F);
        rotate("antenna_left", Mth.sin(age * 0.13F + 1) * 0.08F, 0, -Mth.sin(age * 0.07F + 1) * 0.06F);
        ModelPart shards = parts.get("shards");
        if (shards != null) {
            shards.yRot += age * 0.06F;
            shards.y += Mth.sin(age * 0.08F) * 1.0F;
        }
        if (floating && parts.containsKey("body")) parts.get("body").y += Mth.sin(age * 0.1F) * 1.2F;
    }

    private void rotate(String name, float x, float y, float z) {
        ModelPart p = parts.get(name);
        if (p == null) return;
        p.xRot += x;
        p.yRot += y;
        p.zRot += z;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        root.render(pose, buffer, light, overlay, color);
    }
}
