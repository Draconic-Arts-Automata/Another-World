package nz.co.draconicartsautomata.tensura_anotherworld.races.world.gen;

import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What is found in the Spirit World: villages, ruins, trials and floating isles ({@code scripts/races/gen-places.py} draws them); and the True Dragons' lairs. */
public final class SpiritPlaces {
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Races.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Races.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<SpiritPlaceStructure>> PLACE = STRUCTURES.register("spirit_place",
            () -> () -> SpiritPlaceStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("spirit_piece", () -> SpiritPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<LairStructure>> LAIR = STRUCTURES.register("dragon_lair", () -> () -> LairStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> LAIR_PIECE = PIECES.register("dragon_lair", () -> LairPiece::new);

    private SpiritPlaces() {
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }
}
