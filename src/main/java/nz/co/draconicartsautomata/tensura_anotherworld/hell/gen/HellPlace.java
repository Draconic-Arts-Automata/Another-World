package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** One lord's place per domain. Which building it is stands in the structure's data file. */
public class HellPlace extends Structure {
   public enum Kind implements StringRepresentable {
      WHITE_PALACE(1, 9, 99), // Testarossa's seat, as season 4 shows it
      THORN_SHRINE(5, 8, 14), // Ultima's
      BROKEN_THRONE(4, 12, 12), // Carrera's
      CRIMSON_KEEP(0, 14, 9), // the other four are our own: the anime hasn't shown them
      STILL_SPIRE(6, 9, 12),
      HOLLOW_CAP(3, 8, 12),
      EMPTY_SEAT(2, 11, 9);

      /** Tensura's number of the daemon line that rules here. */
      final int line;
      /** How far from the middle the ground is measured, and how uneven it may be. */
      final int reach;
      final int slope;

      Kind(int line, int reach, int slope) {
         this.line = line;
         this.reach = reach;
         this.slope = slope;
      }

      @Override
      public String getSerializedName() {
         return this.name().toLowerCase(Locale.ROOT);
      }
   }

   public static final MapCodec<HellPlace> CODEC = RecordCodecBuilder.mapCodec(
      i -> i.group(settingsCodec(i), StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(p -> p.kind)).apply(i, HellPlace::new));
   private static final int[][] SPOTS = {{0, 0}, {24, 0}, {-24, 0}, {0, 24}, {0, -24}, {32, 32}, {-32, -32}, {32, -32}, {-32, 32}, {48, 0}, {-48, 0}, {0, 48}, {0, -48}};

   private final Kind kind;

   public HellPlace(StructureSettings settings, Kind kind) {
      super(settings);
      this.kind = kind;
   }

   @Override
   public StructureType<?> type() {
      return HellGen.PLACE.get();
   }

   @Override
   protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
      for (int[] spot : SPOTS) {
         int x = ctx.chunkPos().getMiddleBlockX() + spot[0];
         int z = ctx.chunkPos().getMiddleBlockZ() + spot[1];
         int lowest = Integer.MAX_VALUE;
         int highest = Integer.MIN_VALUE;
         int middle = 0;
         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               int y = ctx.chunkGenerator().getFirstOccupiedHeight(x + dx * this.kind.reach, z + dz * this.kind.reach, Heightmap.Types.OCEAN_FLOOR_WG,
                  ctx.heightAccessor(), ctx.randomState());
               lowest = Math.min(lowest, y);
               highest = Math.max(highest, y);
               if (dx == 0 && dz == 0) {
                  middle = y;
               }
            }
         }
         if (lowest < 14 || highest - lowest > this.kind.slope || highest > 125) {
            continue;
         }
         BlockPos at = new BlockPos(x, middle, z);
         long seed = ctx.random().nextLong();
         return Optional.of(new GenerationStub(at, builder -> builder.addPiece(new HellPiece(this.kind, seed, at))));
      }
      return Optional.empty();
   }
}
