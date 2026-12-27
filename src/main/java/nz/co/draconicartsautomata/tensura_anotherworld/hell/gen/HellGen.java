package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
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
   public static final DeferredHolder<Feature<?>, VeilFeature> VEIL = FEATURES.register("hell_veil", VeilFeature::new);

   public static final DeferredHolder<Feature<?>, StillWaterFeature> STILL_WATER = FEATURES.register("hell_still_water", StillWaterFeature::new);

   private static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS = DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, "tensura_anotherworld");
   private static final DeferredRegister<MapCodec<? extends DensityFunction>> FUNCTIONS = DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, "tensura_anotherworld");
   private static final DeferredRegister<MapCodec<? extends SurfaceRules.RuleSource>> GROUNDS = DeferredRegister.create(Registries.MATERIAL_RULE, "tensura_anotherworld");
   public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<HellPlacement>> SEAT = PLACEMENTS.register("hell_seat", () -> () -> HellPlacement.CODEC);

   static {
      FUNCTIONS.register("hell_map", () -> HellMapFunction.CODEC);
      GROUNDS.register("hell_ground", () -> HellGround.CODEC);
   }

   private HellGen() {
   }

   public static void register(IEventBus modBus) {
      FEATURES.register(modBus);
      STRUCTURES.register(modBus);
      PIECES.register(modBus);
      PLACEMENTS.register(modBus);
      FUNCTIONS.register(modBus);
      GROUNDS.register(modBus);
   }
}
