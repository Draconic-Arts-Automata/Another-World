package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KilnPoolsTest {
    private static final ResourceLocation IRON = ResourceLocation.fromNamespaceAndPath("tensura", "iron");
    private static final ResourceLocation SILVER = ResourceLocation.fromNamespaceAndPath("tensura", "silver");
    private static final ResourceLocation MAGISTEEL = ResourceLocation.fromNamespaceAndPath("tensura", "magisteel");
    private static final ResourceLocation EMPTY = KilnPools.EMPTY;

    @Test
    void eachPoolHoldsOneTypeUpToCapacity() {
        KilnPools pools = new KilnPools(16);
        assertTrue(pools.accepts(IRON, false, 9));
        pools.add(IRON, false, 9);
        assertFalse(pools.accepts(SILVER, false, 1), "left pool already holds iron");
        assertFalse(pools.accepts(IRON, false, 9), "over capacity");
        assertTrue(pools.accepts(MAGISTEEL, true, 16), "right pool is separate");
    }

    @Test
    void lowMagisteelUsesTensurasRatio() {
        // Tensura: low magisteel ingot = 8 iron + 4 magisteel
        KilnPools pools = new KilnPools(144);
        pools.add(IRON, false, 9);
        pools.add(MAGISTEEL, true, 4);
        assertTrue(pools.canMix(IRON, 8, MAGISTEEL, 4));
        pools.mix(IRON, 8, MAGISTEEL, 4);
        assertEquals(1, pools.left());
        assertEquals(EMPTY, pools.rightType(), "an emptied pool forgets its type");
        assertFalse(pools.canMix(IRON, 8, MAGISTEEL, 4));
    }

    @Test
    void oneSidedRecipesIgnoreTheOtherPool() {
        // pure magisteel: 36 magisteel, no left input
        KilnPools pools = new KilnPools(144);
        pools.add(IRON, false, 3);
        pools.add(MAGISTEEL, true, 36);
        assertTrue(pools.canMix(EMPTY, 0, MAGISTEEL, 36));
        pools.mix(EMPTY, 0, MAGISTEEL, 36);
        assertEquals(3, pools.left(), "left pool untouched");
        assertFalse(pools.canMix(EMPTY, 0, EMPTY, 0), "a recipe needing nothing never runs");
    }
}
