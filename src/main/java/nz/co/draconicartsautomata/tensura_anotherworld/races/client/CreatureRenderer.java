package nz.co.draconicartsautomata.tensura_anotherworld.races.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;

/**
 * Draws one of our creatures: a sculpted body ({@link JsonModel}) - or one of several, picked per creature (an
 * elemental's element) - with its texture, its glow ({@code <body>_glow.png}, drawn full-bright over it where present)
 * and its size, and on a body with a human's parts what it wears ({@link FittedArmor}) and holds.
 */
public class CreatureRenderer<T extends Mob> extends MobRenderer<T, BodyModel<T>> {
    private record Look<T extends Mob>(BodyModel<T> model, ResourceLocation texture, ResourceLocation glow) {
    }

    private final Map<String, Look<T>> looks = new HashMap<>();
    private final Function<T, String> pick;
    private final float scale;
    private Look<T> look;

    /**
     * @param bodies the bodies this draws ({@code geometry/<name>.json}, {@code textures/entity/<name>.png})
     * @param pick   which one a creature wears
     * @param setup  run on each body's model once made (parts shown or hidden)
     */
    public CreatureRenderer(EntityRendererProvider.Context ctx, List<String> bodies, Function<T, String> pick, boolean floating, float scale,
                            float shadow, Consumer<BodyModel<T>> setup) {
        this(ctx, bodies, pick, floating, scale, shadow, true, setup);
    }

    /** @param clad whether it is seen in the armour it wears (a beast's body hides it) */
    public CreatureRenderer(EntityRendererProvider.Context ctx, List<String> bodies, Function<T, String> pick, boolean floating, float scale,
                            float shadow, boolean clad, Consumer<BodyModel<T>> setup) {
        super(ctx, null, shadow);
        this.pick = pick;
        this.scale = scale;
        for (String name : bodies) {
            JsonModel.Baked baked = JsonModel.load(ctx.getResourceManager(), name);
            BodyModel<T> model = new BodyModel<>(baked, floating, baked.translucent() ? RenderType::entityTranslucent : RenderType::entityCutoutNoCull);
            setup.accept(model);
            ResourceLocation glow = Races.id("textures/entity/" + name + "_glow.png");
            looks.put(name, new Look<>(model, Races.id("textures/entity/" + name + ".png"),
                    ctx.getResourceManager().getResource(glow).isPresent() ? glow : null));
        }
        look = looks.get(bodies.get(0));
        model = look.model();
        addLayer(new Glow(this));
        if (clad) addLayer(new FittedArmor<>(this, ctx));
        addLayer(new ItemInHandLayer<>(this, ctx.getItemInHandRenderer()));
    }

    /** A renderer of one body. */
    public static <T extends Mob> CreatureRenderer<T> of(EntityRendererProvider.Context ctx, String body, boolean floating, float scale, float shadow) {
        return new CreatureRenderer<>(ctx, List.of(body), e -> body, floating, scale, shadow, m -> {
        });
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        look = looks.getOrDefault(pick.apply(entity), look);
        model = look.model();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    /** One of the body's arms as its own eyes see it (first person); false if it has none. */
    public boolean renderOwnArm(T entity, PoseStack pose, MultiBufferSource buffers, int light, HumanoidArm side) {
        look = looks.getOrDefault(pick.apply(entity), look);
        return look.model().renderOwnArm(pose, buffers.getBuffer(look.model().renderType(look.texture())), light, side);
    }

    @Override
    protected void scale(T entity, PoseStack pose, float partialTick) {
        pose.scale(scale, scale, scale);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return look.texture();
    }

    /** What glows on the body (its glow texture's opaque texels), full-bright and added over it. */
    private class Glow extends RenderLayer<T, BodyModel<T>> {
        Glow(RenderLayerParent<T, BodyModel<T>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float amount, float partialTick,
                           float age, float headYaw, float headPitch) {
            if (look.glow() == null || entity.isInvisible()) return;
            getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(look.glow())), 0xF000F0, OverlayTexture.NO_OVERLAY, -1);
        }
    }
}
