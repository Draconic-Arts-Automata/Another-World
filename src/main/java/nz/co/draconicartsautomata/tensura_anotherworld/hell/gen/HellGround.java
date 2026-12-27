package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Chooses whose ground lies on a column. Well inside a domain it is the domain's own. Outwards it breaks up into ever
 * smaller and rarer patches on the bare ash of the wilds, and every patch is ringed by tones that lie between the two
 * colours (the shades, from the wilds inwards), so that no two colours meet along a line.
 */
public record HellGround(Map<HellRealm, SurfaceRules.RuleSource> grounds, Map<HellRealm, List<SurfaceRules.RuleSource>> shades) implements SurfaceRules.RuleSource {
   /** How far apart two tones lie, measured in how much of the ground is the domain's. */
   private static final double STEP = 0.17;
   private static final Codec<HellRealm> REALM = StringRepresentable.fromEnum(HellRealm::values);
   static final MapCodec<HellGround> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
         Codec.unboundedMap(REALM, SurfaceRules.RuleSource.CODEC).fieldOf("grounds").forGetter(HellGround::grounds),
         Codec.unboundedMap(REALM, SurfaceRules.RuleSource.CODEC.listOf()).fieldOf("shades").forGetter(HellGround::shades))
      .apply(i, HellGround::new));

   @Override
   public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() {
      return KeyDispatchDataCodec.of(CODEC);
   }

   @Override
   public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
      Map<HellRealm, SurfaceRules.SurfaceRule> rules = new EnumMap<>(HellRealm.class);
      this.grounds.forEach((realm, source) -> rules.put(realm, source.apply(context)));
      Map<HellRealm, SurfaceRules.SurfaceRule[]> between = new EnumMap<>(HellRealm.class);
      this.shades.forEach((realm, sources) -> between.put(realm, sources.stream().map(s -> s.apply(context)).toArray(SurfaceRules.SurfaceRule[]::new)));
      return new Rule(context, HellMap.of(context.randomState), context.randomState.getOrCreateNoise(HellMap.FRAY), rules, between);
   }

   private static final class Rule implements SurfaceRules.SurfaceRule {
      private static final SurfaceRules.SurfaceRule[] NONE = {};
      private final SurfaceRules.Context context;
      private final HellMap map;
      private final NormalNoise fray;
      private final Map<HellRealm, SurfaceRules.SurfaceRule> rules;
      private final Map<HellRealm, SurfaceRules.SurfaceRule[]> shades;
      private int lastX;
      private int lastZ;
      private SurfaceRules.SurfaceRule ground;

      private Rule(SurfaceRules.Context context, HellMap map, NormalNoise fray, Map<HellRealm, SurfaceRules.SurfaceRule> rules,
         Map<HellRealm, SurfaceRules.SurfaceRule[]> shades) {
         this.context = context;
         this.map = map;
         this.fray = fray;
         this.rules = rules;
         this.shades = shades;
      }

      @Override
      public BlockState tryApply(int x, int y, int z) {
         if (this.ground == null || x != this.lastX || z != this.lastZ) {
            this.lastX = x;
            this.lastZ = z;
            this.ground = this.choose(x, z);
         }
         return this.ground.tryApply(x, y, z);
      }

      /** Evenly spread from 0 to 1, in ragged patches. */
      private double fray(int x, int z) {
         return 1.0 / (1.0 + Math.exp(-5.0 * this.fray.getValue(x, 0.0, z)));
      }

      private SurfaceRules.SurfaceRule choose(int x, int z) {
         HellMap.Spot spot = this.map.at(x, z);
         HellRealm lord = spot.domain().realm();
         double fray = this.fray(x, z);
         HellRealm biome = HellRealm.of(this.context.biome.get());
         boolean ours = biome == lord || biome == HellRealm.DUNES && lord == HellRealm.JAUNE;
         HellRealm wilds = biome == HellRealm.RIDGES ? biome : HellRealm.WILDS;
         if (biome != null && (biome.wild() ? spot.inside() > 0.8 : !ours || lord != HellRealm.BLANC && spot.inside() < 0.1)) {
            return this.rules.get(fray < 0.5 ? biome : wilds); // land made by an earlier version reaches in here
         }
         SurfaceRules.SurfaceRule[] between = this.shades.getOrDefault(lord, NONE);
         // at the seat's end all of the ground is the domain's own, at the far end none of it carries even the first tone
         double depth = spot.inside() * (1.0 + STEP * between.length) - fray;
         if (depth <= 0.0) {
            return this.rules.get(wilds);
         }
         int tone = (int)(depth / STEP);
         if (tone < between.length) {
            return between[tone];
         }
         return this.rules.get(lord == HellRealm.JAUNE && this.fray(x + 4096, z) >= (spot.inside() - 0.7) / 0.3 ? HellRealm.DUNES : lord);
      }
   }
}
