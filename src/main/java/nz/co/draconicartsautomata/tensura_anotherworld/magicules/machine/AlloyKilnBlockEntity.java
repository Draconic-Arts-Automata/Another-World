package nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.MagiculesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Emanation;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.KilnPools;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura.TensuraBridge.Melt;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura.TensuraBridge.Mix;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * An automatable Tensura kiln. Melts input with Tensura's own kiln melting recipes into two pools (ordinary
 * metal left, magic metal right) and casts whatever item sits in the target slot with Tensura's own mixing
 * recipes - so every ratio is exactly Tensura's. Melting speed follows the magicule density like the
 * infuser. Slots: 0 input (pipes in), 1 target (a sample, never consumed), 2 output (pipes out).
 */
public class AlloyKilnBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INPUT = 0, TARGET = 1, OUTPUT = 2;
    public static final int CAPACITY = 576;
    /** Synced values; colours and the density are split into 16-bit halves (menu data syncs as shorts). */
    public static final int DATA_PROGRESS = 0, DATA_LEFT = 1, DATA_RIGHT = 2, DATA_SPEED = 3,
            DATA_LEFT_COLOR_LO = 4, DATA_LEFT_COLOR_HI = 5, DATA_RIGHT_COLOR_LO = 6, DATA_RIGHT_COLOR_HI = 7,
            DATA_DENSITY_LO = 8, DATA_DENSITY_HI = 9, DATA_COUNT = 10;
    private static final int MIX_INTERVAL = 10;

    final ItemStackHandler items = new ItemStackHandler(3) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot != INPUT || meltFor(stack).isPresent();
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == TARGET ? 1 : super.getSlotLimit(slot);
        }
    };

    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return 3;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == INPUT ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == OUTPUT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == INPUT && items.isItemValid(slot, stack);
        }
    };

    final KilnPools pools = new KilnPools(CAPACITY);
    private double progress;
    private int meltTicks;
    private double density;
    private int leftColor, rightColor;

    final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            int d = (int) Math.min(Integer.MAX_VALUE, density);
            return switch (index) {
                case DATA_PROGRESS -> meltTicks <= 0 ? 0 : (int) (progress * 1000 / meltTicks);
                case DATA_LEFT -> pools.left();
                case DATA_RIGHT -> pools.right();
                case DATA_SPEED -> (int) Math.min(30_000, speed() * 100);
                case DATA_LEFT_COLOR_LO -> leftColor & 0xFFFF;
                case DATA_LEFT_COLOR_HI -> leftColor >>> 16;
                case DATA_RIGHT_COLOR_LO -> rightColor & 0xFFFF;
                case DATA_RIGHT_COLOR_HI -> rightColor >>> 16;
                case DATA_DENSITY_LO -> d & 0xFFFF;
                case DATA_DENSITY_HI -> d >>> 16;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public AlloyKilnBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.ALLOY_KILN_ENTITY.get(), pos, state);
    }

    public IItemHandler automation() {
        return automation;
    }

    private double speed() {
        return Emanation.speed(density, MagiculesConfig.REFERENCE_DENSITY.get());
    }

    private boolean isMagic(ResourceLocation type) {
        return level != null && TensuraBridge.molten(level, type).map(TensuraBridge.Molten::magic).orElse(false);
    }

    /** A melting recipe for {@code stack} whose output fits the pools right now. */
    private Optional<Melt> meltFor(ItemStack stack) {
        if (level == null || stack.isEmpty()) return Optional.empty();
        for (Melt melt : TensuraBridge.melts(level)) {
            if (melt.input().test(stack)
                    && pools.accepts(melt.primary(), isMagic(melt.primary()), melt.primaryAmount())
                    && pools.accepts(melt.secondary(), isMagic(melt.secondary()), melt.secondaryAmount())) {
                return Optional.of(melt);
            }
        }
        return Optional.empty();
    }

    /** A mixing recipe that casts the target item from what the pools hold. */
    private Optional<Mix> mixForTarget() {
        ItemStack target = items.getStackInSlot(TARGET);
        if (level == null || target.isEmpty()) return Optional.empty();
        for (Mix mix : TensuraBridge.mixes(level)) {
            if (ItemStack.isSameItemSameComponents(mix.output(), target)
                    && pools.canMix(mix.left(), mix.leftAmount(), mix.right(), mix.rightAmount())) {
                return Optional.of(mix);
            }
        }
        return Optional.empty();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AlloyKilnBlockEntity be) {
        if (level.getGameTime() % 20 == 0 || be.density == 0) be.density = TensuraBridge.density(level, pos);
        be.melt();
        if (level.getGameTime() % MIX_INTERVAL == 0) be.mix();
    }

    private void melt() {
        Optional<Melt> melt = meltFor(items.getStackInSlot(INPUT));
        if (melt.isEmpty()) {
            progress = 0;
            meltTicks = 0;
            return;
        }
        Melt m = melt.get();
        meltTicks = Math.max(1, m.ticks());
        progress += speed();
        if (progress >= meltTicks) {
            progress = 0;
            items.extractItem(INPUT, 1, false);
            pools.add(m.primary(), isMagic(m.primary()), m.primaryAmount());
            pools.add(m.secondary(), isMagic(m.secondary()), m.secondaryAmount());
            updateColors();
        }
        setChanged();
    }

    private void mix() {
        Optional<Mix> mix = mixForTarget();
        if (mix.isEmpty()) return;
        Mix m = mix.get();
        if (!items.insertItem(OUTPUT, m.output().copy(), true).isEmpty()) return; // output full: wait
        pools.mix(m.left(), m.leftAmount(), m.right(), m.rightAmount());
        items.insertItem(OUTPUT, m.output().copy(), false);
        updateColors();
        setChanged();
    }

    /** Pours both pools away (the menu's "empty" button) - for switching to another alloy. */
    void emptyPools() {
        pools.clear();
        updateColors();
        setChanged();
    }

    private void updateColors() {
        if (level == null) return;
        leftColor = TensuraBridge.molten(level, pools.leftType()).map(TensuraBridge.Molten::argb).orElse(0);
        rightColor = TensuraBridge.molten(level, pools.rightType()).map(TensuraBridge.Molten::argb).orElse(0);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        updateColors();
    }

    public void dropContents(Level level, BlockPos pos) {
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(INPUT));
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(TARGET));
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(OUTPUT));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putDouble("progress", progress);
        tag.putString("left_type", pools.leftType().toString());
        tag.putInt("left", pools.left());
        tag.putString("right_type", pools.rightType().toString());
        tag.putInt("right", pools.right());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        progress = tag.getDouble("progress");
        ResourceLocation leftType = ResourceLocation.tryParse(tag.getString("left_type"));
        ResourceLocation rightType = ResourceLocation.tryParse(tag.getString("right_type"));
        pools.set(leftType == null ? KilnPools.EMPTY : leftType, tag.getInt("left"),
                rightType == null ? KilnPools.EMPTY : rightType, tag.getInt("right"));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.tensura_anotherworld.alloy_kiln");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new AlloyKilnMenu(id, inventory, this);
    }
}
