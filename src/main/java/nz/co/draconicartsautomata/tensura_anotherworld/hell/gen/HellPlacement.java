package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/** Puts a Primordial's seat in the middle of each domain of its colour. It counts as a random spread, so that /locate knows it. */
public class HellPlacement extends RandomSpreadStructurePlacement {
   static final MapCodec<HellPlacement> CODEC = StringRepresentable.fromEnum(HellRealm::values).fieldOf("realm").xmap(HellPlacement::new, p -> p.realm);
   private static final int SPACING = HellMap.SQUARE / 16;
   private final HellRealm realm;

   private HellPlacement(HellRealm realm) {
      super(SPACING, SPACING / 2, RandomSpreadType.LINEAR, realm.ordinal());
      this.realm = realm;
   }

   @Override
   public int spacing() { // whatever another mod makes of the number given above
      return SPACING;
   }

   @Override
   public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
      HellMap map = HellMap.of(seed);
      int sx = Math.floorDiv(x, SPACING);
      int sz = Math.floorDiv(z, SPACING);
      return map == null ? new ChunkPos(sx * SPACING, sz * SPACING) : map.chunkInSquare(sx, sz);
   }

   @Override
   protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
      HellMap.Domain domain = HellMap.of(state.randomState()).nearest(x * 16 + 8, z * 16 + 8);
      return domain.realm() == this.realm && domain.x() >> 4 == x && domain.z() >> 4 == z;
   }

   @Override
   public StructurePlacementType<?> type() {
      return HellGen.SEAT.get();
   }
}
