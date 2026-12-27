package nz.co.draconicartsautomata.tensura_anotherworld.hell.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The rain that never stops over Bleu's domain. It belongs to the land and not to the weather, which Hell shares with the
 * overworld, so it neither waits for a storm there nor falls anywhere else.
 */
final class HellRain {
   static final ResourceLocation DOMAIN = Hell.id("hell_glacier");
   private static final ResourceLocation DROPS = ResourceLocation.withDefaultNamespace("textures/environment/rain.png");
   private static final int FAR = 10;
   private static final int SPLASHES = 34;

   private HellRain() {
   }

   private static boolean falls(ClientLevel level, BlockPos pos) {
      return level.getBiome(pos).is(DOMAIN);
   }

   /** One upright sheet of drops for each column around the eye, turned towards it and ending on the ground or a roof. */
   static void draw(ClientLevel level, int ticks, float partial, LightTexture light, double eyeX, double eyeY, double eyeZ, float strength) {
      int far = Minecraft.useFancyGraphics() ? FAR : FAR / 2;
      int x0 = Mth.floor(eyeX);
      int y0 = Mth.floor(eyeY);
      int z0 = Mth.floor(eyeZ);
      float time = (ticks & 131071) + partial;
      BufferBuilder sheets = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      for (int x = x0 - far; x <= x0 + far; x++) {
         for (int z = z0 - far; z <= z0 + far; z++) {
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            int low = Math.max(y0 - far, ground);
            int high = Math.max(y0 + far, ground);
            float awayX = (float)(x + 0.5 - eyeX);
            float awayZ = (float)(z + 0.5 - eyeZ);
            float away = Mth.sqrt(awayX * awayX + awayZ * awayZ);
            if (low == high || away > far || away < 0.01F || !falls(level, pos.set(x, y0, z))) {
               continue;
            }
            long own = Mth.getSeed(x, 0, z);
            float speed = 2.6F + (own >> 20 & 255) / 255.0F;
            float fall = -(time * speed / 32.0F + (own >> 32 & 255) / 32.0F) % 32.0F;
            float seen = (1.0F - away * away / (far * far)) * 0.55F * strength;
            int lit = LevelRenderer.getLightColor(level, pos.set(x, Math.max(ground, y0), z));
            float sideX = -awayZ / away * 0.5F;
            float sideZ = awayX / away * 0.5F;
            float top = (float)(high - eyeY);
            float foot = (float)(low - eyeY);
            float vTop = low * 0.25F + fall;
            float vFoot = high * 0.25F + fall;
            sheets.addVertex(awayX - sideX, top, awayZ - sideZ).setUv(0.0F, vTop).setColor(0.75F, 0.85F, 1.0F, seen).setLight(lit);
            sheets.addVertex(awayX + sideX, top, awayZ + sideZ).setUv(1.0F, vTop).setColor(0.75F, 0.85F, 1.0F, seen).setLight(lit);
            sheets.addVertex(awayX + sideX, foot, awayZ + sideZ).setUv(1.0F, vFoot).setColor(0.75F, 0.85F, 1.0F, seen).setLight(lit);
            sheets.addVertex(awayX - sideX, foot, awayZ - sideZ).setUv(0.0F, vFoot).setColor(0.75F, 0.85F, 1.0F, seen).setLight(lit);
         }
      }
      MeshData mesh = sheets.build();
      if (mesh == null) {
         return;
      }
      light.turnOnLightLayer();
      RenderSystem.disableCull();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.enableDepthTest();
      RenderSystem.depthMask(Minecraft.useShaderTransparency());
      RenderSystem.setShader(GameRenderer::getParticleShader);
      RenderSystem.setShaderTexture(0, DROPS);
      RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      BufferUploader.drawWithShader(mesh);
      RenderSystem.depthMask(true);
      RenderSystem.enableCull();
      RenderSystem.disableBlend();
      light.turnOffLightLayer();
   }

   /** Splashes on the ground and the pools, and the sound of it: muffled under a roof. */
   static void tick(ClientLevel level, int ticks, Camera camera, float strength) {
      ParticleStatus wanted = Minecraft.getInstance().options.particles().get();
      RandomSource random = level.random;
      BlockPos eye = camera.getBlockPosition();
      BlockPos heard = null;
      int count = Math.round(SPLASHES * strength / (wanted == ParticleStatus.ALL ? 1 : 2));
      for (int i = 0; i < count; i++) {
         BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, eye.offset(random.nextInt(21) - 10, 0, random.nextInt(21) - 10));
         if (Math.abs(top.getY() - eye.getY()) > FAR || !falls(level, top)) {
            continue;
         }
         heard = top;
         if (wanted != ParticleStatus.MINIMAL) {
            double ripple = level.getFluidState(top.below()).isEmpty() ? 0.0 : -0.1;
            level.addParticle(ParticleTypes.RAIN, top.getX() + random.nextDouble(), top.getY() + ripple, top.getZ() + random.nextDouble(), 0.0, 0.0, 0.0);
         }
      }
      if (heard != null && ticks % 4 == 0) {
         boolean roof = heard.getY() > eye.getY() + 1 && level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, eye).getY() > eye.getY();
         level.playLocalSound(heard, roof ? SoundEvents.WEATHER_RAIN_ABOVE : SoundEvents.WEATHER_RAIN, SoundSource.WEATHER, (roof ? 0.1F : 0.2F) * strength, roof ? 0.5F : 1.0F, false);
      }
   }
}
