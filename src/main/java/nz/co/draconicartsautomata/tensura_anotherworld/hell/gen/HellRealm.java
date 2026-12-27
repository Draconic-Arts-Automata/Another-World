package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.biome.Biome;

/**
 * The Primordials' domains, in the order that tools/hell/gen_world.py counts them, and the wilds between them. Noir never
 * kept a domain. The number is Tensura's for the line of daemons that belongs to the colour.
 */
public enum HellRealm implements StringRepresentable {
   ROUGE("tensura:underworld_red_sands", 0),
   BLANC("tensura_anotherworld:hell_blood_meadow", 1),
   JAUNE("tensura_anotherworld:hell_yellow_wastes", 4),
   VIOLET("tensura_anotherworld:hell_thorn_depths", 5),
   VERT("tensura_anotherworld:hell_green_rot", 3),
   BLEU("tensura_anotherworld:hell_glacier", 6),
   /** The outer dunes of Jaune's domain. */
   DUNES("tensura:underworld_sands", 4),
   /** The two landscapes of the wilds, which belong to nobody: slate ridges, and the battlefield. */
   RIDGES("tensura:underworld_spikes", -1),
   WILDS("tensura:underworld_barrens", -1);

   static final int LORDS = 6;
   private static final HellRealm[] ALL = values();
   private final ResourceLocation biome;
   public final int line;

   HellRealm(String biome, int line) {
      this.biome = ResourceLocation.parse(biome);
      this.line = line;
   }

   /** How wide the domain is. Blanc's is smaller, because a mountain has to hide it. */
   double size() {
      return this == BLANC ? 0.7 : 1.0;
   }

   boolean wild() {
      return this.line < 0;
   }

   static HellRealm lord(int number) {
      return ALL[number];
   }

   /** Null for the Abyss and for biomes that aren't ours. */
   static HellRealm of(Holder<Biome> biome) {
      for (HellRealm realm : ALL) {
         if (biome.is(realm.biome)) {
            return realm;
         }
      }
      return null;
   }

   @Override
   public String getSerializedName() {
      return this.name().toLowerCase(Locale.ROOT);
   }
}
