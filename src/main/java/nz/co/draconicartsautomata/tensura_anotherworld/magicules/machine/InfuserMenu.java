package nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class InfuserMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private final ContainerData data;

    /** Client side: contents and values arrive through the menu sync. */
    public InfuserMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, new ItemStackHandler(2), new SimpleContainerData(InfuserBlockEntity.DATA_COUNT),
                ContainerLevelAccess.NULL);
    }

    InfuserMenu(int id, Inventory inventory, InfuserBlockEntity be) {
        this(id, inventory, be.items, be.data, ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()));
    }

    private InfuserMenu(int id, Inventory inventory, IItemHandler items, ContainerData data, ContainerLevelAccess access) {
        super(ModRegistries.INFUSER_MENU.get(), id);
        this.access = access;
        this.data = data;
        addSlot(new SlotItemHandler(items, InfuserBlockEntity.INPUT, 56, 35));
        addSlot(new SlotItemHandler(items, InfuserBlockEntity.OUTPUT, 116, 35) {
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

    /** Progress 0..1. */
    public float progress() {
        return data.get(InfuserBlockEntity.DATA_PROGRESS) / 1000f;
    }

    /** Magicule density at the machine. */
    public int density() {
        return (data.get(InfuserBlockEntity.DATA_DENSITY_HI) << 16) | (data.get(InfuserBlockEntity.DATA_DENSITY_LO) & 0xFFFF);
    }

    /** The current recipe's minimum density (0 = none). */
    public int minDensity() {
        return (data.get(InfuserBlockEntity.DATA_MIN_HI) << 16) | (data.get(InfuserBlockEntity.DATA_MIN_LO) & 0xFFFF);
    }

    /** Recipe speed multiplier. */
    public float speed() {
        return data.get(InfuserBlockEntity.DATA_SPEED) / 100f;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, InfuserBlockEntity.INPUT, InfuserBlockEntity.INPUT + 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModRegistries.INFUSER.get());
    }
}
