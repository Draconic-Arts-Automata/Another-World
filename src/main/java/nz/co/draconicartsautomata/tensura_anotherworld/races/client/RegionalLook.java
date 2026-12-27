package nz.co.draconicartsautomata.tensura_anotherworld.races.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import nz.co.draconicartsautomata.tensura_anotherworld.races.network.RacesPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Variants;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * A creature's regional look: it is drawn by its own renderer (Tensura's or anyone's) through buffers that tint every
 * vertex - sand-pale, frost-pale, moss-dark - so no renderer needs to know about it.
 */
public final class RegionalLook {
    private static boolean drawing;

    private RegionalLook() {
    }

    static void onRender(RenderLivingEvent.Pre<?, ?> event) {
        if (drawing) return;
        LivingEntity entity = event.getEntity();
        Integer region = RacesPayloads.SHOWN.get(entity.getId());
        if (region == null || region <= 0 || region >= Variants.Region.values().length) return;
        int tint = Variants.Region.values()[region].tint();
        event.setCanceled(true);
        @SuppressWarnings("unchecked")
        LivingEntityRenderer<LivingEntity, ?> renderer = (LivingEntityRenderer<LivingEntity, ?>) event.getRenderer();
        float yaw = Mth.lerp(event.getPartialTick(), entity.yRotO, entity.getYRot());
        drawing = true;
        try {
            renderer.render(entity, yaw, event.getPartialTick(), event.getPoseStack(), new Tinted(event.getMultiBufferSource(), tint), event.getPackedLight());
        } finally {
            drawing = false;
        }
    }

    private record Tinted(MultiBufferSource source, int tint) implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return new TintedConsumer(source.getBuffer(type), (tint >> 16) & 255, (tint >> 8) & 255, tint & 255);
        }
    }

    private record TintedConsumer(VertexConsumer inner, int r, int g, int b) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            inner.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            inner.setColor(red * r / 255, green * g / 255, blue * b / 255, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            inner.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            inner.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            inner.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            inner.setNormal(x, y, z);
            return this;
        }
    }
}
