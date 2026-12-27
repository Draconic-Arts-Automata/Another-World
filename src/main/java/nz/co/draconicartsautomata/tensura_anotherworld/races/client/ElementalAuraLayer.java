package nz.co.draconicartsautomata.tensura_anotherworld.races.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Elements;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.LineRace;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/**
 * An elemental player shimmers with its element: a slowly moving glow over the body, in the element's colour (an
 * elemental is a materialised spirit, not a creature of flesh). Fairies, being incarnated, don't.
 */
public class ElementalAuraLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation AURA = ResourceLocation.fromNamespaceAndPath("tensura_anotherworld", "textures/entity/elemental_aura.png");
    private final PlayerModel<AbstractClientPlayer> glow;

    public ElementalAuraLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean slim) {
        super(parent);
        glow = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.35F), slim), 64, 64).bakeRoot(), slim);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float amount,
                       float partialTick, float age, float headYaw, float headPitch) {
        Optional<ManasRaceInstance> race = RaceAPI.getRaceFrom(player).getRace();
        if (race.isEmpty() || !(race.get().getRace() instanceof LineRace line) || !line.spec().isSpiritBorn()) return;
        Optional<Affinity> element = Elements.of(race.get());
        if (element.isEmpty()) return;
        getParentModel().copyPropertiesTo(glow);
        glow.prepareMobModel(player, limbSwing, amount, partialTick);
        glow.setupAnim(player, limbSwing, amount, age, headYaw, headPitch);
        float shift = age * 0.004F;
        int c = element.get().color();
        glow.renderToBuffer(pose, buffers.getBuffer(RenderType.energySwirl(AURA, shift % 1.0F, shift * 0.7F % 1.0F)), light, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.color(255, FastColor.ARGB32.red(c), FastColor.ARGB32.green(c), FastColor.ARGB32.blue(c)));
    }
}
