package nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

public class AlloyKilnMenu extends AbstractContainerMenu {
    /** {@link #clickMenuButton} id of the "empty pools" button. */
    public static final int BUTTON_EMPTY = 0;

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final @Nullable AlloyKilnBlockEntity kiln;

    /** Client side: contents and values arrive through the menu sync. */
    public AlloyKilnMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, new ItemStackHandler(3), new SimpleContainerData(AlloyKilnBlockEntity.DATA_COUNT),
                ContainerLevelAccess.NULL, null);
    }

    AlloyKilnMenu(int id, Inventory inventory, AlloyKilnBlockEntity be) {
        this(id, inventory, be.items, be.data, ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()), be);
    }

    private AlloyKilnMenu(int id, Inventory inventory, IItemHandler items, ContainerData data, ContainerLevelAccess access,
                          @Nullable AlloyKilnBlockEntity kiln) {
        super(ModRegistries.ALLOY_KILN_MENU.get(), id);
        this.access = access;
        this.data = data;
        this.kiln = kiln;
        addSlot(new SlotItemHandler(items, AlloyKilnBlockEntity.INPUT, 44, 35));
        addSlot(new SlotItemHandler(items, AlloyKilnBlockEntity.TARGET, 116, 17));
        addSlot(new SlotItemHandler(items, AlloyKilnBlockEntity.OUTPUT, 116, 53) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
    }

    public int get(int index) {
        return data.get(index);
    }

    /** Joins two synced 16-bit halves back into an int. */
    public int joined(int lo, int hi) {
        return (data.get(hi) << 16) | (data.get(lo) & 0xFFFF);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_EMPTY && kiln != null) {
            kiln.emptyPools();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 3) {
            if (!moveItemStackTo(stack, 3, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, AlloyKilnBlockEntity.INPUT, AlloyKilnBlockEntity.INPUT + 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModRegistries.ALLOY_KILN.get());
    }
}
