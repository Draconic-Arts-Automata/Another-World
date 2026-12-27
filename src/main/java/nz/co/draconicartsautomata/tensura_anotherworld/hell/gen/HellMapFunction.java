package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Hands the map of the domains to the terrain and to the choice of biomes. */
public record HellMapFunction(DensityFunction.NoiseHolder shape, Value value, HellMap map) implements DensityFunction.SimpleFunction {
   public enum Value implements StringRepresentable {
      /** The number of the nearest domain. */
      REALM(0.0, HellRealm.LORDS),
      /** 0 in the wilds, 1 well inside the domain. */
      INSIDE(0.0, 1.0),
      /** As inside, for the choice of biomes: Blanc's domain only shows under the mountain that hides it, but there entirely. */
      SEEN(0.0, 1.0),
      /** Blocks to the seat. */
      AWAY(0.0, HellMap.SQUARE * 2.0),
      /** Blocks to the middle of the way that leads to the seat. */
      PATH(0.0, 1000.0);

      private final double min;
      private final double max;

      Value(double min, double max) {
         this.min = min;
         this.max = max;
      }

      @Override
      public String getSerializedName() {
         return this.name().toLowerCase(Locale.ROOT);
      }
   }

   static final MapCodec<HellMapFunction> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
      DensityFunction.NoiseHolder.CODEC.fieldOf("shape").forGetter(HellMapFunction::shape),
      StringRepresentable.fromEnum(Value::values).fieldOf("value").forGetter(HellMapFunction::value)
   ).apply(i, (shape, value) -> new HellMapFunction(shape, value, null)));
   private static final KeyDispatchDataCodec<HellMapFunction> KEY = KeyDispatchDataCodec.of(CODEC);

   @Override
   public double compute(FunctionContext at) {
      if (this.map == null) { // not bound to a world yet
         return this.value.min;
      }
      HellMap.Spot spot = this.map.at(at.blockX(), at.blockZ());
      return switch (this.value) {
         case REALM -> spot.domain().realm().ordinal();
         case INSIDE -> spot.inside();
         case SEEN -> spot.domain().realm() != HellRealm.BLANC ? spot.inside() : this.map.underVeil(at.blockX(), at.blockY(), at.blockZ()) ? 1.0 : 0.0;
         case AWAY -> spot.away();
         case PATH -> spot.path();
      };
   }

   @Override
   public DensityFunction mapAll(Visitor visitor) {
      NoiseHolder bound = visitor.visitNoise(this.shape);
      return visitor.apply(new HellMapFunction(bound, this.value, bound.noise() == null ? null : new HellMap(bound.noise())));
   }

   @Override
   public double minValue() {
      return this.value.min;
   }

   @Override
   public double maxValue() {
      return this.value.max;
   }

   @Override
   public KeyDispatchDataCodec<? extends DensityFunction> codec() {
      return KEY;
   }
}
