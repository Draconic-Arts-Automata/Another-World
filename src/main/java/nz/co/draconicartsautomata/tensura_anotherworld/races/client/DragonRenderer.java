package nz.co.draconicartsautomata.tensura_anotherworld.races.client;

import com.mojang.blaze3d.vertex.PoseStack;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.TrueDragon;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Draws a True Dragon, 1.6 times its sculpt's size, with the light in its scales. */
public class DragonRenderer extends MobRenderer<TrueDragon, DragonModel> {
    private static final float SCALE = 1.6F;
    private final ResourceLocation texture;

    public DragonRenderer(EntityRendererProvider.Context ctx, String body) {
        super(ctx, new DragonModel(JsonModel.load(ctx.getResourceManager(), body)), 3.0F);
        texture = Races.id("textures/entity/" + body + ".png");
        addLayer(new Glow(this, Races.id("textures/entity/" + body + "_glow.png")));
    }

    @Override
    protected void scale(TrueDragon dragon, PoseStack pose, float partialTick) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    @Override
    protected float getFlipDegrees(TrueDragon dragon) {
        return 0;
    }

    @Override
    public ResourceLocation getTextureLocation(TrueDragon dragon) {
        return texture;
    }

    private static class Glow extends RenderLayer<TrueDragon, DragonModel> {
        private final RenderType glow;

        Glow(RenderLayerParent<TrueDragon, DragonModel> parent, ResourceLocation texture) {
            super(parent);
            glow = RenderType.entityTranslucentEmissive(texture);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, TrueDragon dragon, float limbSwing, float amount, float partialTick, float age,
                           float headYaw, float headPitch) {
            if (!dragon.isInvisible()) getParentModel().renderToBuffer(pose, buffers.getBuffer(glow), 0xF000F0, OverlayTexture.NO_OVERLAY, -1);
        }
    }
}
