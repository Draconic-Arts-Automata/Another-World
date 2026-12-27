package nz.co.draconicartsautomata.tensura_anotherworld.races.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.TrueDragon;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/**
 * A True Dragon's sculpted body, moved: its wings are drawn spread and fold on the ground, its neck and tail bend joint
 * by joint, and it lies down to sleep. The poses are {@code scripts/races/bodies/dragons.py}'s, blended.
 */
public class DragonModel extends EntityModel<TrueDragon> {
    private final ModelPart root;
    private final Map<String, ModelPart> parts = new HashMap<>();

    public DragonModel(JsonModel.Baked baked) {
        super(RenderType::entityCutoutNoCull);
        root = baked.root();
        for (String leg : new String[]{"right_leg", "left_leg", "right_arm", "left_arm"}) parts.put(leg, root.getChild(leg));
        ModelPart body = root.getChild("body");
        parts.put("body", body);
        chain(body, "neck_1", "neck_2", "head", "jaw");
        chain(body, "tail_1", "tail_2", "tail_3", "tail_4");
        chain(body, "wing_right", "wing_right_tip");
        chain(body, "wing_left", "wing_left_tip");
    }

    private void chain(ModelPart from, String... names) {
        for (String name : names) parts.put(name, from = from.getChild(name));
    }

    @Override
    public void setupAnim(TrueDragon dragon, float limbSwing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = Mth.clamp(age - dragon.tickCount, 0, 1);
        float fly = Mth.lerp(partial, dragon.flyingWas, dragon.flying), lie = Mth.lerp(partial, dragon.lyingWas, dragon.lying) * (1 - fly), stand = 1 - fly;
        wings(age, fly);
        legs(limbSwing, amount, fly, lie);
        float breath = Mth.sin(age * 0.05F);
        turn("neck_1", 0.5F * fly + 0.95F * lie + 0.03F * breath, 0.3F * lie, 0);
        turn("neck_2", 0.3F * fly + 0.45F * lie, 0.15F * lie, 0);
        turn("head", -0.5F * fly - 0.75F * lie - 0.03F * breath, 0.2F * lie, 0);
        float yaw = headYaw * Mth.DEG_TO_RAD * (1 - lie) / 3;
        for (String joint : new String[]{"neck_1", "neck_2", "head"}) turn(joint, 0, yaw, 0);
        turn("head", headPitch * Mth.DEG_TO_RAD * (1 - lie), 0, 0);
        for (int i = 1; i <= 4; i++) {
            float sway = Mth.sin(age * 0.08F - i * 0.7F) * 0.1F * (1 - lie);
            turn("tail_" + i, fly * 0.05F * Mth.sin(age * 0.25F - i), sway + lie * (0.25F + 0.1F * i), 0);
        }
        parts.get("body").y += 17 * lie + Mth.sin(age * 0.25F) * 1.5F * fly + breath * 0.4F * stand;
        act(dragon, partial);
    }

    private void wings(float age, float fly) {
        float beat = Mth.sin(age * 0.25F), late = Mth.sin(age * 0.25F - 1);
        float y = 0.95F * (1 - fly), z = Mth.lerp(fly, 0.95F, 0.2F + 0.5F * beat);
        float tipY = 0.5F * (1 - fly), tipZ = Mth.lerp(fly, -0.9F, 0.1F + 0.45F * late);
        turn("wing_right", 0, y, z);
        turn("wing_left", 0, -y, -z);
        turn("wing_right_tip", 0, tipY, tipZ);
        turn("wing_left_tip", 0, -tipY, -tipZ);
    }

    private void legs(float swing, float amount, float fly, float lie) {
        float step = Mth.cos(swing * 0.35F) * 0.7F * Math.min(1, amount) * (1 - fly) * (1 - lie);
        turn("right_leg", step + 1.1F * fly - 1.3F * lie, 0.3F * lie, 0);
        turn("left_leg", -step + 1.1F * fly - 1.3F * lie, -0.3F * lie, 0);
        turn("right_arm", -step + 0.9F * fly - 1.35F * lie, 0.2F * lie, 0);
        turn("left_arm", step + 0.9F * fly - 1.35F * lie, -0.2F * lie, 0);
    }

    /** A bite, a sweep of the tail, a breath: over what it does otherwise. */
    private void act(TrueDragon dragon, float partial) {
        float bite = through(dragon, dragon.bitAt, TrueDragon.BITE_TICKS, partial);
        if (bite < 1) {
            float lunge = Mth.sin(bite * Mth.PI), gape = bite < 0.5F ? Mth.sin(bite * Mth.TWO_PI) : 0;
            turn("neck_1", 0.55F * lunge, 0, 0);
            turn("neck_2", 0.35F * lunge, 0, 0);
            turn("head", -0.6F * lunge, 0, 0);
            turn("jaw", 0.8F * gape, 0, 0);
        }
        float sweep = through(dragon, dragon.sweptAt, TrueDragon.TAIL_TICKS, partial);
        if (sweep < 1) for (int i = 1; i <= 4; i++) turn("tail_" + i, 0, Mth.sin(sweep * Mth.TWO_PI) * 0.45F, 0);
        float breathe = through(dragon, dragon.breathedAt, TrueDragon.BREATH_TICKS, partial);
        if (breathe < 1) {
            float open = Math.min(1, Math.min(breathe, 1 - breathe) * 6);
            turn("neck_1", 0.25F * open, 0, 0);
            turn("neck_2", 0.3F * open, 0, 0);
            turn("head", -0.35F * open, 0, 0);
            turn("jaw", 0.7F * open, 0, 0);
        }
    }

    /** How far through something it is that began at {@code since}, 1 once over. */
    private static float through(TrueDragon dragon, int since, int ticks, float partial) {
        return Mth.clamp((dragon.tickCount + partial - since) / ticks, 0, 1);
    }

    private void turn(String name, float x, float y, float z) {
        ModelPart part = parts.get(name);
        part.xRot += x;
        part.yRot += y;
        part.zRot += z;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        root.render(pose, buffer, light, overlay, color);
    }
}
