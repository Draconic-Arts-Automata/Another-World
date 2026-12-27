package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import net.minecraft.resources.ResourceLocation;

/**
 * The Alloy Kiln's two molten pools, the way Tensura's kiln keeps them: the left pool holds one ordinary
 * metal (iron, silver, gold...), the right pool one magic metal (magisteel). Each holds one type at a time.
 * Pure state + rules; the block entity owns an instance.
 */
public final class KilnPools {
    /** Tensura's "no molten type". */
    public static final ResourceLocation EMPTY = ResourceLocation.withDefaultNamespace("air");

    private final int capacity;
    private ResourceLocation leftType = EMPTY, rightType = EMPTY;
    private int left, right;

    public KilnPools(int capacity) {
        this.capacity = capacity;
    }

    /** Whether {@code amount} of {@code type} fits in the pool its {@code magic} flag selects. */
    public boolean accepts(ResourceLocation type, boolean magic, int amount) {
        if (type.equals(EMPTY) || amount <= 0) return true;
        ResourceLocation current = magic ? rightType : leftType;
        int filled = magic ? right : left;
        return (current.equals(EMPTY) || current.equals(type)) && filled + amount <= capacity;
    }

    public void add(ResourceLocation type, boolean magic, int amount) {
        if (type.equals(EMPTY) || amount <= 0) return;
        if (magic) {
            rightType = type;
            right += amount;
        } else {
            leftType = type;
            left += amount;
        }
    }

    /** Whether the pools hold enough for a mix needing {@code leftAmount} of {@code leftNeed} etc. */
    public boolean canMix(ResourceLocation leftNeed, int leftAmount, ResourceLocation rightNeed, int rightAmount) {
        boolean leftOk = leftNeed.equals(EMPTY) || (leftType.equals(leftNeed) && left >= leftAmount);
        boolean rightOk = rightNeed.equals(EMPTY) || (rightType.equals(rightNeed) && right >= rightAmount);
        return leftOk && rightOk && !(leftNeed.equals(EMPTY) && rightNeed.equals(EMPTY));
    }

    public void mix(ResourceLocation leftNeed, int leftAmount, ResourceLocation rightNeed, int rightAmount) {
        if (!leftNeed.equals(EMPTY)) left -= leftAmount;
        if (!rightNeed.equals(EMPTY)) right -= rightAmount;
        if (left <= 0) {
            left = 0;
            leftType = EMPTY;
        }
        if (right <= 0) {
            right = 0;
            rightType = EMPTY;
        }
    }

    public void clear() {
        left = right = 0;
        leftType = rightType = EMPTY;
    }

    public int capacity() {
        return capacity;
    }

    public ResourceLocation leftType() {
        return leftType;
    }

    public ResourceLocation rightType() {
        return rightType;
    }

    public int left() {
        return left;
    }

    public int right() {
        return right;
    }

    /** Restores saved state (amounts of 0 clear the type). */
    public void set(ResourceLocation leftType, int left, ResourceLocation rightType, int right) {
        this.leftType = left > 0 ? leftType : EMPTY;
        this.left = Math.max(0, left);
        this.rightType = right > 0 ? rightType : EMPTY;
        this.right = Math.max(0, right);
    }
}
