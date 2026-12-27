package nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.MagiculesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Emanation;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura.TensuraBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Slot 0 input, slot 1 output. Works at {@code density / reference_density} recipe-ticks per game tick,
 * so it crawls in thin air and races inside a saturated lair.
 */
public class InfuserBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    /** Synced values: progress per mille, density low/high 16 bits, speed x100. */
    public static final int DATA_PROGRESS = 0, DATA_DENSITY_LO = 1, DATA_DENSITY_HI = 2, DATA_SPEED = 3,
            DATA_MIN_LO = 4, DATA_MIN_HI = 5, DATA_COUNT = 6;

    final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        // The machine itself fills the output; pipes (automation) and the menu slot keep others out of it.
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == OUTPUT || recipeFor(stack).isPresent();
        }
    };

    /** What pipes and AE2 see: insert into the input, extract from the output. */
    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return 2;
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
            return slot == INPUT && items.isItemValid(INPUT, stack);
        }
    };

    private double progress;
    private double density;
    private int time;
    private double minDensity;

    final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            int d = (int) Math.min(Integer.MAX_VALUE, density);
            return switch (index) {
                case DATA_PROGRESS -> time <= 0 ? 0 : (int) (progress * 1000 / time);
                case DATA_DENSITY_LO -> d & 0xFFFF;
                case DATA_DENSITY_HI -> d >>> 16;
                case DATA_SPEED -> (int) Math.min(30_000, speed() * 100);
                case DATA_MIN_LO -> (int) minDensity & 0xFFFF;
                case DATA_MIN_HI -> (int) minDensity >>> 16;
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

    public InfuserBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.INFUSER_ENTITY.get(), pos, state);
    }

    public IItemHandler automation() {
        return automation;
    }

    /** Zero below the recipe's minimum density: the conversion doesn't happen at all there. */
    private double speed() {
        if (density < minDensity) return 0;
        return Emanation.speed(density, MagiculesConfig.REFERENCE_DENSITY.get());
    }

    private Optional<RecipeHolder<InfusionRecipe>> recipeFor(ItemStack stack) {
        if (level == null || stack.isEmpty()) return Optional.empty();
        return level.getRecipeManager().getRecipeFor(ModRegistries.INFUSION.get(), new SingleRecipeInput(stack), level);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, InfuserBlockEntity be) {
        if (level.getGameTime() % 20 == 0 || be.density == 0) be.density = TensuraBridge.density(level, pos);
        ItemStack input = be.items.getStackInSlot(INPUT);
        Optional<RecipeHolder<InfusionRecipe>> recipe = be.recipeFor(input);
        if (recipe.isEmpty()) {
            be.progress = 0;
            be.time = 0;
            be.minDensity = 0;
            return;
        }
        InfusionRecipe r = recipe.get().value();
        be.time = r.time();
        be.minDensity = r.minDensity();
        ItemStack result = r.assemble(new SingleRecipeInput(input), level.registryAccess());
        if (!be.items.insertItem(OUTPUT, result, true).isEmpty()) return; // output full: wait
        be.progress += be.speed();
        if (be.progress >= r.time()) {
            be.progress = 0;
            be.items.extractItem(INPUT, 1, false);
            be.items.insertItem(OUTPUT, result, false);
        }
        be.setChanged();
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putDouble("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        progress = tag.getDouble("progress");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.tensura_anotherworld.infuser");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new InfuserMenu(id, inventory, this);
    }
}
