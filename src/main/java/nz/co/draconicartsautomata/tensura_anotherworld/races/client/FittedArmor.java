package nz.co.draconicartsautomata.tensura_anotherworld.races.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.joml.Vector3f;

/**
 * What a sculpted body wears: vanilla's own armour layer (so dyes, trims, enchantments and other mods' armour all draw
 * as they do on a player) on an unseen human whose parts are moved and stretched onto the body's: each to the box its
 * geometry gives it ({@code "armor"}, worked out by bodykit). GeckoLib's armour takes only a human's joints, not a
 * stretch, so a body wearing any of it has it all at one size, the body's height.
 */
final class FittedArmor<T extends LivingEntity> extends RenderLayer<T, BodyModel<T>> {
    private static final String GECKO = "software.bernie.geckolib.renderer.GeoArmorRenderer";
    private final HumanoidModel<T> human;
    private final HumanoidArmorLayer<T, HumanoidModel<T>, HumanoidModel<T>> armor;
    private final CustomHeadLayer<T, HumanoidModel<T>> headgear;

    FittedArmor(RenderLayerParent<T, BodyModel<T>> parent, EntityRendererProvider.Context ctx) {
        super(parent);
        human = new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER));
        RenderLayerParent<T, HumanoidModel<T>> wearer = new RenderLayerParent<>() {
            @Override
            public HumanoidModel<T> getModel() {
                return human;
            }

            @Override
            public ResourceLocation getTextureLocation(T entity) {
                return parent.getTextureLocation(entity);
            }
        };
        armor = new HumanoidArmorLayer<>(wearer, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), ctx.getModelManager());
        headgear = new CustomHeadLayer<>(wearer, ctx.getModelSet(), ctx.getItemInHandRenderer());
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float amount, float partialTick,
                       float age, float headYaw, float headPitch) {
        BodyModel<T> body = getParentModel();
        if (body.armor().isEmpty()) return;
        boolean stiff = false;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            stiff |= isStiff(entity, slot);
        fit(body, 0);
        headgear.render(pose, buffers, light, entity, limbSwing, amount, partialTick, age, headYaw, headPitch);
        if (!stiff) {
            armor.render(pose, buffers, light, entity, limbSwing, amount, partialTick, age, headYaw, headPitch);
            return;
        }
        float size = body.standing() / 32.0F;                      // a human stands 32 model pixels
        fit(body, size);
        pose.pushPose();
        pose.scale(size, size, size);
        armor.render(pose, buffers, light, entity, limbSwing, amount, partialTick, age, headYaw, headPitch);
        pose.popPose();
    }

    private boolean isStiff(T entity, EquipmentSlot slot) {
        ItemStack stack = entity.getItemBySlot(slot);
        if (stack.isEmpty()) return false;
        for (Class<?> c = IClientItemExtensions.of(stack).getHumanoidArmorModel(entity, stack, slot, human).getClass(); c != null; c = c.getSuperclass())
            if (c.getName().equals(GECKO)) return true;
        return false;
    }

    /** Puts the human's parts on the body's; {@code size} 0 stretches each to its box, else each keeps a human's shape at that size. */
    private void fit(BodyModel<T> body, float size) {
        human.hat.visible = true;
        for (Map.Entry<String, ModelPart> e : Map.of("head", human.head, "body", human.body, "right_arm", human.rightArm, "left_arm", human.leftArm,
                "right_leg", human.rightLeg, "left_leg", human.leftLeg).entrySet()) {
            List<ModelPart> chain = body.chain(e.getKey());
            float[] fit = body.armor().get(e.getKey()), cut = BodyModel.HUMAN.get(e.getKey());
            ModelPart bone = chain.getLast(), part = e.getValue();
            float[] s = new float[3], off = new float[3];
            for (int i = 0; i < 3; i++) {
                s[i] = size > 0 ? size : (fit[i + 3] - fit[i]) / (cut[i + 3] - cut[i]);
                off[i] = (fit[i + 3] + fit[i]) / 2 - s[i] * (cut[i + 3] + cut[i]) / 2;
            }
            Vector3f at = new Vector3f(off).rotateX(bone.xRot).rotateY(bone.yRot).rotateZ(bone.zRot);
            for (ModelPart up : chain) at.add(up.x, up.y, up.z);
            float unit = size > 0 ? size : 1;
            part.setPos(at.x / unit, at.y / unit, at.z / unit);
            part.setRotation(bone.xRot, bone.yRot, bone.zRot);
            part.xScale = size > 0 ? 1 : s[0];
            part.yScale = size > 0 ? 1 : s[1];
            part.zScale = size > 0 ? 1 : s[2];
        }
        human.hat.copyFrom(human.head);
        human.young = false;
    }
}
