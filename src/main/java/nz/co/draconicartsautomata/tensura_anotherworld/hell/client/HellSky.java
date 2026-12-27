package nz.co.draconicartsautomata.tensura_anotherworld.hell.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The sky of Hell. Every domain has its own, and the one overhead turns into the next while you walk over the border. */
public final class HellSky extends DimensionSpecialEffects {
   public static final ResourceLocation ID = Hell.id("hell");
   private static final ResourceLocation CLOUDS = Hell.id("textures/environment/hell_clouds.png");
   private static final int AROUND = 48;
   private static final int UP = 14;
   private static final float R = 100.0F;
   private static final float SECONDS = 2.5F;
   private final float[][] stars = stars();
   private final float[][] shards = shards();
   private static final ResourceLocation HIDDEN = VeilView.DOMAIN;
   private static final int AWAY = 84;
   private static final int STEP = 12;
   private static final long PAUSE = 150L;
   private HellLook now;
   private HellLook goal;
   private Vec3 fog;
   private Vec3 fogGoal;
   private long measured;
   private long last;

   public HellSky() {
      super(Float.NaN, true, SkyType.NONE, false, false);
   }

   @Override
   public Vec3 getBrightnessDependentFogColor(Vec3 colour, float brightness) {
      return this.fog == null ? colour : this.fog;
   }

   @Override
   public boolean isFoggyAt(int x, int z) {
      return false;
   }

   /** Hell has no weather but the rain over Bleu's domain. */
   @Override
   public boolean renderSnowAndRain(ClientLevel level, int ticks, float partial, LightTexture light, double x, double y, double z) {
      if (this.now != null && this.now.rain() > 0.02F) {
         HellRain.draw(level, ticks, partial, light, x, y, z, this.now.rain());
      }
      return true;
   }

   @Override
   public boolean tickRain(ClientLevel level, int ticks, Camera camera) {
      if (this.now != null && this.now.rain() > 0.02F) {
         HellRain.tick(level, ticks, camera, this.now.rain());
      }
      return true;
   }

   private HellLook look(ClientLevel level, Vec3 at) {
      long time = Util.getMillis();
      if (this.goal == null || time - this.measured > PAUSE) {
         this.measured = time;
         this.measure(level, at);
      }
      float passed = (time - this.last) / 1000.0F;
      this.last = time;
      boolean arrived = this.now == null || this.fog == null || passed > 5.0F;
      float step = arrived ? 1.0F : 1.0F - (float)Math.exp(-passed / SECONDS * 2.0F);
      this.now = arrived ? this.goal : this.now.towards(this.goal, step);
      this.fog = arrived ? this.fogGoal : this.fog.lerp(this.fogGoal, step);
      return this.now;
   }

   /** Sky and fog are the mean of the land around, near land counting most, so they change over the same wide strip as the ground. */
   private void measure(ClientLevel level, Vec3 at) {
      Map<Holder<Biome>, Float> seen = new HashMap<>();
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      boolean hidden = level.getBiome(BlockPos.containing(at)).is(HIDDEN);
      float all = 0.0F;
      for (int x = -AWAY; x <= AWAY; x += STEP) {
         for (int z = -AWAY; z <= AWAY; z += STEP) {
            pos.set(at.x + x, at.y, at.z + z);
            float d = (x * x + z * z) / (float)(AWAY * AWAY);
            if (d > 1.0F || !level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
               continue;
            }
            Holder<Biome> biome = level.getBiome(pos);
            if (biome.is(HIDDEN) != hidden) {
               continue; // the mountain over Blanc's domain gives nothing away, and nothing of the wilds is seen from under it
            }
            float weight = (1.0F - d) * (1.0F - d);
            seen.merge(biome, weight, Float::sum);
            all += weight;
         }
      }
      if (all == 0.0F) {
         seen.put(level.getBiome(BlockPos.containing(at)), 1.0F);
      }
      HellLook look = null;
      float before = 0.0F;
      for (Map.Entry<Holder<Biome>, Float> one : seen.entrySet()) {
         float share = one.getValue();
         HellLook its = HellLook.of(one.getKey().unwrapKey().map(ResourceKey<Biome>::location).orElse(ID));
         before += share;
         look = look == null ? its : look.towards(its, share / before);
      }
      this.goal = look;
      // far land fades into the horizon behind it
      this.fogGoal = new Vec3(look.horizon()[0] * 0.8, look.horizon()[1] * 0.8, look.horizon()[2] * 0.8);
   }

   @Override
   public boolean renderSky(ClientLevel level, int ticks, float partial, Matrix4f view, Camera camera, Matrix4f projection, boolean foggy, Runnable setupFog) {
      HellLook look = this.look(level, camera.getPosition());
      PoseStack pose = new PoseStack();
      pose.mulPose(view);
      Matrix4f m = pose.last().pose();
      float time = (ticks + partial) / 20.0F;
      RenderSystem.depthMask(false);
      RenderSystem.disableCull();
      RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      RenderSystem.setShader(GameRenderer::getPositionColorShader);
      this.dome(m, look);
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      if (look.stars() > 0.02F) {
         this.starfield(m, look, time);
      }
      if (look.clouds() > 0.02F) {
         this.clouds(m, look, time, camera.getPosition());
      }
      if (look.shards() > 0.02F) {
         RenderSystem.setShader(GameRenderer::getPositionColorShader);
         this.flying(m, look, time);
      }
      RenderSystem.disableBlend();
      RenderSystem.enableCull();
      RenderSystem.depthMask(true);
      setupFog.run();
      return true;
   }

   /** Below the horizon the dome keeps the fog's colour, so floating isles have no black hole under them. */
   private static float[] at(HellLook look, float height) {
      if (height <= 0.0F) {
         float t = Math.min(1.0F, -height * 1.6F);
         return new float[]{look.horizon()[0] * (1.0F - 0.55F * t), look.horizon()[1] * (1.0F - 0.55F * t), look.horizon()[2] * (1.0F - 0.55F * t)};
      }
      float t = height < 0.32F ? height / 0.32F : (height - 0.32F) / 0.68F;
      t = t * t * (3.0F - 2.0F * t);
      float[] a = height < 0.32F ? look.horizon() : look.middle();
      float[] b = height < 0.32F ? look.middle() : look.zenith();
      return new float[]{Mth.lerp(t, a[0], b[0]), Mth.lerp(t, a[1], b[1]), Mth.lerp(t, a[2], b[2])};
   }

   private void dome(Matrix4f m, HellLook look) {
      BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
      for (int i = -UP; i < UP; i++) {
         float y0 = Mth.sin(i * Mth.HALF_PI / UP);
         float y1 = Mth.sin((i + 1) * Mth.HALF_PI / UP);
         float r0 = Mth.sqrt(1.0F - y0 * y0);
         float r1 = Mth.sqrt(Math.max(0.0F, 1.0F - y1 * y1));
         float[] c0 = at(look, y0);
         float[] c1 = at(look, y1);
         for (int j = 0; j < 24; j++) {
            float a0 = Mth.TWO_PI * j / 24.0F;
            float a1 = Mth.TWO_PI * (j + 1) / 24.0F;
            b.addVertex(m, Mth.cos(a0) * r0 * R, y0 * R, Mth.sin(a0) * r0 * R).setColor(c0[0], c0[1], c0[2], 1.0F);
            b.addVertex(m, Mth.cos(a1) * r0 * R, y0 * R, Mth.sin(a1) * r0 * R).setColor(c0[0], c0[1], c0[2], 1.0F);
            b.addVertex(m, Mth.cos(a1) * r1 * R, y1 * R, Mth.sin(a1) * r1 * R).setColor(c1[0], c1[1], c1[2], 1.0F);
            b.addVertex(m, Mth.cos(a0) * r1 * R, y1 * R, Mth.sin(a0) * r1 * R).setColor(c1[0], c1[1], c1[2], 1.0F);
         }
      }
      draw(b);
   }

   /** Two sheets of torn cloud on a flat ceiling, fading out towards the horizon, drifting at different speeds. */
   private void clouds(Matrix4f m, HellLook look, float time, Vec3 eye) {
      RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
      RenderSystem.setShaderTexture(0, CLOUDS);
      for (int sheet = 0; sheet < 2; sheet++) {
         float scale = sheet == 0 ? 0.0052F : 0.0095F;
         float drift = time * (sheet == 0 ? 0.0011F : 0.0019F);
         float ox = (float)(eye.x * 0.00004) + drift + sheet * 0.37F;
         float oz = (float)(eye.z * 0.00004) + drift * 0.4F;
         float high = sheet == 0 ? 17.0F : 24.0F;
         float shade = sheet == 0 ? 1.0F : 0.72F;
         BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
         float[] rings = {0.0F, 14.0F, 32.0F, 60.0F, 105.0F, 175.0F};
         float[] seen = {0.75F, 0.85F, 1.0F, 0.95F, 0.55F, 0.0F};
         for (int i = 0; i < rings.length - 1; i++) {
            for (int j = 0; j < AROUND; j++) {
               float a0 = Mth.TWO_PI * j / AROUND;
               float a1 = Mth.TWO_PI * (j + 1) / AROUND;
               cloud(b, m, a0, rings[i], high, scale, ox, oz, look, shade, seen[i]);
               cloud(b, m, a1, rings[i], high, scale, ox, oz, look, shade, seen[i]);
               cloud(b, m, a1, rings[i + 1], high, scale, ox, oz, look, shade, seen[i + 1]);
               cloud(b, m, a0, rings[i + 1], high, scale, ox, oz, look, shade, seen[i + 1]);
            }
         }
         draw(b);
      }
   }

   private static void cloud(BufferBuilder b, Matrix4f m, float a, float r, float high, float scale, float ox, float oz, HellLook look, float shade, float seen) {
      float x = Mth.cos(a) * r;
      float z = Mth.sin(a) * r;
      b.addVertex(m, x, high, z).setUv(x * scale + ox, z * scale * 1.7F + oz)
         .setColor(look.cloud()[0] * shade, look.cloud()[1] * shade, look.cloud()[2] * shade, seen * look.clouds());
   }

   private void starfield(Matrix4f m, HellLook look, float time) {
      BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
      for (float[] s : this.stars) {
         float light = look.stars() * s[6] * (0.75F + 0.25F * Mth.sin(time * s[7] + s[7] * 40.0F));
         quad(b, m, s, light);
      }
      draw(b);
   }

   private static void quad(BufferBuilder b, Matrix4f m, float[] s, float light) {
      Vector3f way = new Vector3f(s[0], s[1], s[2]);
      Vector3f right = new Vector3f(way).cross(0.0F, 1.0F, 0.01F).normalize().mul(s[3]);
      Vector3f up = new Vector3f(way).cross(right).normalize().mul(s[3]);
      way.mul(R * 0.95F);
      for (int i = 0; i < 4; i++) {
         float u = i == 0 || i == 3 ? -1.0F : 1.0F;
         float v = i < 2 ? -1.0F : 1.0F;
         b.addVertex(m, way.x + right.x * u + up.x * v, way.y + right.y * u + up.y * v, way.z + right.z * u + up.z * v).setColor(s[4], 0.86F, s[5], light);
      }
   }

   /** Broken stone hanging far off, slowly turning: eight-sided splinters lit from above. */
   private void flying(Matrix4f m, HellLook look, float time) {
      BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
      Matrix4f place = new Matrix4f();
      Vector3f[] p = new Vector3f[6];
      for (float[] s : this.shards) {
         place.identity().rotateY(s[0] + time * 0.0016F).rotateZ(s[1]).translate(R * 0.8F, 0.0F, 0.0F)
            .rotateXYZ(s[3] + time * s[6], s[4] + time * s[6] * 0.7F, s[5]);
         float w = s[2] * 0.42F;
         p[0] = new Vector3f(0.0F, s[2], 0.0F);
         p[1] = new Vector3f(0.0F, -s[2] * 0.8F, 0.0F);
         p[2] = new Vector3f(w, 0.1F * s[2], 0.0F);
         p[3] = new Vector3f(0.0F, 0.25F * s[2], w * 0.8F);
         p[4] = new Vector3f(-w * 0.8F, -0.1F * s[2], 0.0F);
         p[5] = new Vector3f(0.0F, 0.0F, -w);
         for (Vector3f v : p) {
            place.transformPosition(v);
         }
         for (int i = 0; i < 4; i++) {
            Vector3f a = p[2 + i];
            Vector3f c = p[2 + (i + 1) % 4];
            face(b, m, p[0], a, c, look);
            face(b, m, p[1], c, a, look);
         }
      }
      draw(b);
   }

   private static void face(BufferBuilder b, Matrix4f m, Vector3f p, Vector3f q, Vector3f r, HellLook look) {
      Vector3f normal = new Vector3f(q).sub(p).cross(new Vector3f(r).sub(p)).normalize();
      float lit = 0.34F + 0.66F * Mth.clamp(0.5F + 0.5F * normal.y + 0.25F * normal.x, 0.0F, 1.0F);
      float[] haze = look.middle();
      float red = Mth.lerp(0.25F, 0.90F * lit, haze[0]);
      float green = Mth.lerp(0.25F, 0.86F * lit, haze[1]);
      float blue = Mth.lerp(0.25F, 0.97F * lit, haze[2]);
      b.addVertex(m, p.x, p.y, p.z).setColor(red, green, blue, look.shards());
      b.addVertex(m, q.x, q.y, q.z).setColor(red, green, blue, look.shards());
      b.addVertex(m, r.x, r.y, r.z).setColor(red, green, blue, look.shards());
   }

   private static void draw(BufferBuilder b) {
      MeshData mesh = b.build();
      if (mesh != null) {
         BufferUploader.drawWithShader(mesh);
      }
   }

   private static float[][] stars() {
      RandomSource random = RandomSource.create(7L);
      float[][] all = new float[700][];
      for (int i = 0; i < all.length; i++) {
         float y = 0.05F + 0.95F * random.nextFloat();
         float a = random.nextFloat() * Mth.TWO_PI;
         float r = Mth.sqrt(1.0F - y * y);
         float big = random.nextFloat();
         all[i] = new float[]{Mth.cos(a) * r, y, Mth.sin(a) * r, 0.08F + 0.16F * big * big * big, 0.75F + 0.25F * random.nextFloat(),
            0.8F + 0.2F * random.nextFloat(), 0.35F + 0.65F * random.nextFloat(), 0.4F + random.nextFloat() * 1.6F};
      }
      return all;
   }

   private static float[][] shards() {
      RandomSource random = RandomSource.create(4L);
      float[][] all = new float[90][];
      for (int i = 0; i < all.length; i++) {
         float big = random.nextFloat();
         all[i] = new float[]{random.nextFloat() * Mth.TWO_PI, 0.07F + 1.05F * random.nextFloat() * random.nextFloat(), 0.35F + 1.7F * big * big,
            random.nextFloat() * 6.0F, random.nextFloat() * 6.0F, random.nextFloat() * 6.0F, 0.01F + 0.03F * random.nextFloat()};
      }
      return all;
   }

   /** The light of the domain overhead lies on everything the sky reaches. */
   @Override
   public void adjustLightmapColors(ClientLevel level, float partial, float skyDarken, float blockRedFlicker, float skyLight, int blockX, int skyY, Vector3f colors) {
      HellLook look = this.now;
      if (look == null) {
         return;
      }
      float sky = skyY / 15.0F;
      float lamp = blockX / 15.0F;
      float reach = sky * (1.0F - 0.75F * lamp);
      colors.mul(Mth.lerp(reach, 1.0F, look.light()[0] * look.night()), Mth.lerp(reach, 1.0F, look.light()[1] * look.night()),
         Mth.lerp(reach, 1.0F, look.light()[2] * look.night()));
   }
}
