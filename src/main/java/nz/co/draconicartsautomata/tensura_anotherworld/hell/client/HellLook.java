package nz.co.draconicartsautomata.tensura_anotherworld.hell.client;

import java.util.HashMap;
import java.util.Map;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * How the sky and the light of one domain look: colours at the zenith, half way up and at the horizon, the clouds, how many
 * stars and shards of stone hang there, the tint that lies on everything under it, and how hard it rains. The yellow, violet and white domains
 * and the purple sky over the dunes follow the anime, the rest are our own.
 */
record HellLook(float[] zenith, float[] middle, float[] horizon, float[] cloud, float clouds, float stars, float shards, float[] light, float night, float rain) {
   private static final Map<ResourceLocation, HellLook> LOOKS = new HashMap<>();
   private static final HellLook PLAIN;

   static {
      ResourceLocation barrens = tensura("underworld_barrens");
      //                       zenith    middle    horizon   cloud     clouds stars shards light     dim
      put(barrens,             0x0B0508, 0x2A101B, 0x7A2E22, 0x4A2A30, 0.75F, 0.1F, 0.3F, 0xFFDDD2, 1.00F);
      put(tensura("underworld_spikes"), 0x04030F, 0x140E38, 0x3E2F86, 0x2C2358, 0.35F, 1.0F, 0.2F, 0xDAD6FF, 0.95F);
      put(tensura("underworld_sands"), 0x4A0550, 0x7E0F78, 0xA81C96, 0x5E0A66, 0.70F, 0.0F, 1.0F, 0xFFF0E4, 1.00F);
      put(tensura("underworld_red_sands"), 0x1A0404, 0x5A120A, 0xD8551E, 0x2A0A08, 0.65F, 0.0F, 0.2F, 0xFFD2B4, 0.92F);
      put(Hell.id("hell_yellow_wastes"), 0x060106, 0x2E0630, 0x8A1478, 0x6E1262, 0.45F, 0.5F, 1.0F, 0xFFF2D8, 0.96F);
      put(Hell.id("hell_blood_meadow"), 0x7A0410, 0xA80C1C, 0xC22030, 0xB9A9A9, 0.95F, 0.0F, 0.35F, 0xFFE2DE, 1.00F);
      put(Hell.id("hell_thorn_depths"), 0x02100F, 0x08322F, 0x1E8074, 0x04201E, 0.80F, 0.0F, 0.0F, 0xB4F0E4, 0.88F);
      put(HellRain.DOMAIN,      0x070D1C, 0x12213F, 0x2C4A7C, 0x1A2942, 1.00F, 0.0F, 0.0F, 0xCADBFF, 0.96F);
      put(Hell.id("hell_green_rot"), 0x10180A, 0x384A12, 0x9AAE34, 0x26330C, 0.85F, 0.0F, 0.0F, 0xE6F2B8, 0.95F);
      put(Hell.id("hell_abyss"), 0x000000, 0x020104, 0x0A0612, 0x000000, 0.00F, 0.0F, 0.0F, 0xC4B6E0, 0.60F);
      PLAIN = LOOKS.get(barrens);
   }

   static HellLook of(ResourceLocation biome) {
      return LOOKS.getOrDefault(biome, PLAIN);
   }

   HellLook towards(HellLook other, float t) {
      return new HellLook(mix(this.zenith, other.zenith, t), mix(this.middle, other.middle, t), mix(this.horizon, other.horizon, t), mix(this.cloud, other.cloud, t),
         Mth.lerp(t, this.clouds, other.clouds), Mth.lerp(t, this.stars, other.stars), Mth.lerp(t, this.shards, other.shards), mix(this.light, other.light, t),
         Mth.lerp(t, this.night, other.night), Mth.lerp(t, this.rain, other.rain));
   }

   private static float[] mix(float[] a, float[] b, float t) {
      return new float[]{Mth.lerp(t, a[0], b[0]), Mth.lerp(t, a[1], b[1]), Mth.lerp(t, a[2], b[2])};
   }

   private static void put(ResourceLocation biome, int zenith, int middle, int horizon, int cloud, float clouds, float stars, float shards, int light, float night) {
      LOOKS.put(biome, new HellLook(rgb(zenith), rgb(middle), rgb(horizon), rgb(cloud), clouds, stars, shards, rgb(light), night, biome.equals(HellRain.DOMAIN) ? 1.0F : 0.0F));
   }

   private static float[] rgb(int c) {
      return new float[]{(c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F};
   }

   private static ResourceLocation tensura(String path) {
      return ResourceLocation.fromNamespaceAndPath("tensura", path);
   }
}
