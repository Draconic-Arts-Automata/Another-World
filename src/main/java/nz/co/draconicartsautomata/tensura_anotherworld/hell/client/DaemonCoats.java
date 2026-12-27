package nz.co.draconicartsautomata.tensura_anotherworld.hell.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import io.github.manasmods.tensura.client.entity.monster.GreaterDaemonRenderer;
import io.github.manasmods.tensura.client.entity.monster.LesserDaemonRenderer;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
import io.github.manasmods.tensura.entity.monster.LesserDaemonEntity;
import java.io.IOException;
import java.io.InputStream;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.world.HellDaemons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Lesser and greater daemons in the colour of their line. The picture is whatever Tensura, or a resource pack, has for them:
 * its skin is dyed in memory when such a daemon is first seen, and nothing of it is kept or shipped.
 */
final class DaemonCoats {
   /** For each of Tensura's lines, the colour of the skin in shadow and in light: red, white, black, green, yellow, purple, blue. */
   private static final int[][] SKIN = {{0x2A0408, 0xC81E22}, {0x6E6470, 0xF6F0F2}, {0x08070B, 0x3E3A48}, {0x10240C, 0x5FA33A}, {0x3A2106, 0xE8B332}, {0x1C0A30, 0x8E4BD0}, {0x071430, 0x3F7FD8}};

   private DaemonCoats() {
   }

   static ResourceLocation dyed(Entity daemon, ResourceLocation plain) {
      int line = daemon.getData(HellDaemons.LINE.get());
      if (line < 0 || line >= SKIN.length) {
         return plain;
      }
      ResourceLocation id = Hell.id("dyed/" + line + "/" + plain.getPath());
      TextureManager textures = Minecraft.getInstance().getTextureManager();
      if (textures.getTexture(id, MissingTextureAtlasSprite.getTexture()) == MissingTextureAtlasSprite.getTexture()) {
         textures.register(id, new Dyed(plain, SKIN[line]));
      }
      return id;
   }

   static final class Lesser extends LesserDaemonRenderer {
      Lesser(EntityRendererProvider.Context context) {
         super(context);
      }

      @Override
      public ResourceLocation getTextureLocation(LesserDaemonEntity daemon) {
         return dyed(daemon, super.getTextureLocation(daemon));
      }
   }

   static final class Greater extends GreaterDaemonRenderer {
      Greater(EntityRendererProvider.Context context) {
         super(context);
      }

      @Override
      public ResourceLocation getTextureLocation(GreaterDaemonEntity daemon) {
         return dyed(daemon, super.getTextureLocation(daemon));
      }
   }

   private static final class Dyed extends AbstractTexture {
      private final ResourceLocation plain;
      private final int[] skin;

      private Dyed(ResourceLocation plain, int[] skin) {
         this.plain = plain;
         this.skin = skin;
      }

      @Override
      public void load(ResourceManager resources) throws IOException {
         try (InputStream in = resources.open(this.plain); NativeImage image = NativeImage.read(in)) {
            for (int x = 0; x < image.getWidth(); x++) {
               for (int y = 0; y < image.getHeight(); y++) {
                  image.setPixelRGBA(x, y, dye(image.getPixelRGBA(x, y), this.skin));
               }
            }
            TextureUtil.prepareImage(this.getId(), image.getWidth(), image.getHeight());
            image.upload(0, 0, 0, false);
         }
      }
   }

   /** Only the rosy skin takes the dye; horns, claws, fur, cloth and eyes stay as they are. Colours are stored as ABGR. */
   static int dye(int abgr, int[] skin) {
      int r = abgr & 255;
      int g = abgr >> 8 & 255;
      int b = abgr >> 16 & 255;
      boolean rosy = r > g + 14 && r > b && b >= g;
      if (abgr >>> 24 == 0 || !rosy) {
         return abgr;
      }
      float light = Mth.clamp((r - 40) / 105.0F, 0.0F, 1.0F);
      int red = Mth.lerpInt(light, skin[0] >> 16 & 255, skin[1] >> 16 & 255);
      int green = Mth.lerpInt(light, skin[0] >> 8 & 255, skin[1] >> 8 & 255);
      int blue = Mth.lerpInt(light, skin[0] & 255, skin[1] & 255);
      return abgr & 0xFF000000 | blue << 16 | green << 8 | red;
   }
}
