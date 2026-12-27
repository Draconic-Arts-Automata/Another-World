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
      WHITE_PALACE(1), // Testarossa's seat, as season 4 shows it
      THORN_SHRINE(5), // Ultima's
      BROKEN_THRONE(4), // Carrera's
      CRIMSON_KEEP(0), // the other four are our own: the anime hasn't shown them
      STILL_SPIRE(6),
      HOLLOW_CAP(3),
      EMPTY_SEAT(2);

      /** Tensura's number of the daemon line that rules here. */
      final int line;

      Kind(int line) {
         this.line = line;
      }

      @Override
      public String getSerializedName() {
         return this.name().toLowerCase(Locale.ROOT);
      }
   }

   public static final MapCodec<HellPlace> CODEC = RecordCodecBuilder.mapCodec(
      i -> i.group(settingsCodec(i), StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(p -> p.kind)).apply(i, HellPlace::new));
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
      int x = ctx.chunkPos().getMiddleBlockX();
      int z = ctx.chunkPos().getMiddleBlockZ();
      int y = ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
      BlockPos at = new BlockPos(x, y, z);
      long seed = ctx.random().nextLong();
      return Optional.of(new GenerationStub(at, builder -> builder.addPiece(new HellPiece(this.kind, seed, at))));
   }
}
