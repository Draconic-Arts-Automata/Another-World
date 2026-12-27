package nz.co.draconicartsautomata.tensura_anotherworld.races.world.gen;

import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HouseLayout;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen.HousePiece;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.ElementalEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.SpiritMerchant;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A building of the Spirit World, drawn as a hamlet's are: {@code S} is where a merchant of its element stands, {@code s}
 * a lesser elemental, {@code C} a chest with the place's loot.
 */
public class SpiritPiece extends HousePiece {
    private final Affinity element;
    private final String loot;
    private final boolean aloft;

    SpiritPiece(HouseLayout layout, Affinity element, String loot, boolean aloft, Rotation rotation, BlockPos min) {
        super(SpiritPlaces.PIECE.get(), layout, "", "", "", rotation, min);
        this.element = element;
        this.loot = loot;
        this.aloft = aloft;
    }

    public SpiritPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(SpiritPlaces.PIECE.get(), tag);
        element = Affinity.byName(tag.getString("Element")).orElse(Affinity.FLAME);
        loot = tag.getString("Loot");
        aloft = tag.getBoolean("Aloft");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super.addAdditionalSaveData(ctx, tag);
        tag.putString("Element", element.getSerializedName());
        tag.putString("Loot", loot);
        tag.putBoolean("Aloft", aloft);
    }

    @Override
    protected boolean founded() {
        return !aloft;
    }

    @Override
    protected void placed(WorldGenLevel level, BlockPos pos, char c, RandomSource random) {
        if (c == 'C' && !loot.isEmpty()) {
            RandomizableContainer.setBlockEntityLootTable(level, random, pos, ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(loot)));
        } else if (c == 'S') {
            SpiritMerchant merchant = RacesEntities.SPIRIT_MERCHANT.get().create(level.getLevel());
            if (merchant == null) return;
            merchant.become(element);
            stand(level, pos, merchant);
        } else if (c == 's') {
            ElementalEntity spirit = RacesEntities.ELEMENTAL.get().create(level.getLevel());
            if (spirit == null) return;
            spirit.become(element, 1);
            stand(level, pos, spirit);
        }
    }

    private static void stand(WorldGenLevel level, BlockPos pos, Mob mob) {
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        mob.setPersistenceRequired();
        level.addFreshEntityWithPassengers(mob);
    }
}
