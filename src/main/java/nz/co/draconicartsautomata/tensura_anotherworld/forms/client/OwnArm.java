package nz.co.draconicartsautomata.tensura_anotherworld.forms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Locale;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.races.client.CreatureRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.RenderUtil;

/**
 * The bare arm of a form's body, drawn where the player's own is in first person: our sculpted bodies' (as long as a
 * human's), a model built like a player's (a goblin), Tensura's GeckoLib ones by their arm bone (orc, lizardman), and
 * for a body without arms the soft limb its form gives it a colour for (a slime). Any other body shows no hand.
 */
final class OwnArm {
    private static final ResourceLocation BLOB = ResourceLocation.withDefaultNamespace("textures/entity/slime/slime.png");
    private static ModelPart blob;

    private OwnArm() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void render(LivingEntity body, Optional<Integer> hand, PoseStack pose, MultiBufferSource buffers, int light, HumanoidArm side) {
        EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body);
        boolean right = side == HumanoidArm.RIGHT;
        if (hand.isPresent()) {
            blob(hand.get(), pose, buffers, light, right);
        } else if (renderer instanceof CreatureRenderer creature) {
            creature.renderOwnArm((Mob) body, pose, buffers, light, side);
        } else if (renderer instanceof GeoEntityRenderer geo) {
            geo.getGeoModel().getBakedModel(geo.getGeoModel().getModelResource((software.bernie.geckolib.animatable.GeoAnimatable) body));
            Optional<GeoBone> arm = geo.getGeoModel().getBone(right ? "RightArm" : "LeftArm");
            if (arm.isEmpty()) arm = geo.getGeoModel().getBone(right ? "rightArm" : "leftArm");
            if (arm.isEmpty()) return;
            GeoBone bone = arm.get();
            pose.pushPose();
            // GeckoLib's models stand upright, y up; a player's arm hangs from its shoulder, y down
            pose.translate((right ? -5 : 5) / 16F, 2 / 16F, 0);
            pose.scale(-1, -1, 1);
            pose.translate(-bone.getPivotX() / 16F, -bone.getPivotY() / 16F, -bone.getPivotZ() / 16F);
            geoBone(geo, bone, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(geo.getTextureLocation(body))), light);
            pose.popPose();
        } else if (renderer instanceof LivingEntityRenderer living && living.getModel() instanceof HumanoidModel human) {
            ModelPart arm = right ? human.rightArm : human.leftArm;
            PartPose was = arm.storePose();
            boolean shown = arm.visible;
            arm.loadPose(PartPose.offset(right ? -5 : 5, 2, 0));
            arm.visible = true;
            arm.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(renderer.getTextureLocation(body))), light, OverlayTexture.NO_OVERLAY);
            arm.loadPose(was);
            arm.visible = shown;
        }
    }

    /** A bone and those under it at rest, without the places its armour goes. */
    private static void geoBone(GeoEntityRenderer<?> renderer, GeoBone bone, PoseStack pose, VertexConsumer buffer, int light) {
        if (bone.getName().toLowerCase(Locale.ROOT).contains("armor")) return;
        float x = bone.getRotX(), y = bone.getRotY(), z = bone.getRotZ(), px = bone.getPosX(), py = bone.getPosY(), pz = bone.getPosZ();
        BoneSnapshot rest = bone.getInitialSnapshot();
        if (rest != null) {
            bone.updateRotation(rest.getRotX(), rest.getRotY(), rest.getRotZ());
            bone.updatePosition(rest.getOffsetX(), rest.getOffsetY(), rest.getOffsetZ());
        }
        pose.pushPose();
        RenderUtil.prepMatrixForBone(pose, bone);
        renderer.renderCubesOfBone(pose, bone, buffer, light, OverlayTexture.NO_OVERLAY, -1);
        for (GeoBone child : bone.getChildBones()) geoBone(renderer, child, pose, buffer, light);
        pose.popPose();
        bone.updateRotation(x, y, z);
        bone.updatePosition(px, py, pz);
    }

    /** A slime's reach: a core in a see-through skin, in its colour. */
    private static void blob(int colour, PoseStack pose, MultiBufferSource buffers, int light, boolean right) {
        if (blob == null) {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 16).addBox(-3, -3, -3, 6, 6, 6), PartPose.ZERO);
            mesh.getRoot().addOrReplaceChild("skin", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4, -4, 8, 8, 8), PartPose.ZERO);
            blob = LayerDefinition.create(mesh, 64, 32).bakeRoot();
        }
        pose.pushPose();
        pose.translate((right ? -6 : 6) / 16F, 6 / 16F, 0);
        pose.scale(0.55F, 1.5F, 0.55F);
        blob.render(pose, buffers.getBuffer(RenderType.entityTranslucent(BLOB)), light, OverlayTexture.NO_OVERLAY, 0xFF000000 | colour);
        pose.popPose();
    }
}
