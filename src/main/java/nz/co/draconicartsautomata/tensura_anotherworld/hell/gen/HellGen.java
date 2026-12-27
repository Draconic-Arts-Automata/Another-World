package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class HellGen {
   private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, "tensura_anotherworld");
   private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, "tensura_anotherworld");
   private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, "tensura_anotherworld");
   public static final DeferredHolder<Feature<?>, GrowthFeature> GROWTH = FEATURES.register("hell_growth", GrowthFeature::new);
   public static final DeferredHolder<StructureType<?>, StructureType<HellPlace>> PLACE = STRUCTURES.register("hell_place", () -> () -> HellPlace.CODEC);
   public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("hell_place", () -> HellPiece::new);

   private HellGen() {
   }

   public static void register(IEventBus modBus) {
      FEATURES.register(modBus);
      STRUCTURES.register(modBus);
      PIECES.register(modBus);
   }
}
