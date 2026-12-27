package nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura;

import io.github.manasmods.tensura.recipe.KilnMeltingRecipe;
import io.github.manasmods.tensura.recipe.KilnMixingRecipe;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.data.TensuraCustomData;
import io.github.manasmods.tensura.storage.AreaMagiculeHelper;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.chunk.ChunkStorage;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.List;
import java.util.Optional;

/**
 * Every call into Tensura goes through here, so an API change in Tensura touches one file.
 * Magicules live in Tensura's own per-chunk storage; this mod never keeps a parallel density.
 */
public final class TensuraBridge {
    private TensuraBridge() {
    }

    /** A creature's EP (max magicules + max aura), 0 for entities without Tensura's attributes. */
    public static double ep(LivingEntity entity) {
        var attributes = entity.getAttributes();
        if (!attributes.hasAttribute(TensuraAttributes.MAX_MAGICULE) || !attributes.hasAttribute(TensuraAttributes.MAX_AURA)) {
            return 0;
        }
        return EnergyHelper.getMaxEP(entity);
    }

    /** Gives a creature this much EP, all of it at once. */
    public static void setEp(LivingEntity entity, double ep) {
        EnergyHelper.setBaseMaxEP(entity, ep);
        var existence = TensuraStorages.getExistenceFrom(entity);
        if (existence == null) return;
        existence.setMagicule(entity.getAttributeValue(TensuraAttributes.MAX_MAGICULE));
        existence.setAura(entity.getAttributeValue(TensuraAttributes.MAX_AURA));
        existence.markDirty();
    }

    /** The magicules a creature holds now, 0 for entities without Tensura's storage. */
    public static double magicules(LivingEntity entity) {
        var existence = TensuraStorages.getExistenceFrom(entity);
        return existence == null ? 0 : existence.getMagicule();
    }

    /** The chunk's stored base maximum (before biome / dimension modifiers). */
    public static double baseMax(LevelChunk chunk) {
        ChunkStorage storage = TensuraStorages.getChunkFrom(chunk);
        return storage == null ? 0 : storage.getBaseMaxMagicule();
    }

    /** Writes the chunk's stored base maximum and marks the chunk for saving. */
    public static void setBaseMax(LevelChunk chunk, double value) {
        ChunkStorage storage = TensuraStorages.getChunkFrom(chunk);
        if (storage == null) return;
        storage.setMaxMagicule(value);
        storage.markDirty();
    }

    /** The chunk's maximum after biome and dimension modifiers - what creatures and machines see. */
    public static double effectiveMax(LevelChunk chunk) {
        ChunkStorage storage = TensuraStorages.getChunkFrom(chunk);
        return storage == null ? 0 : storage.getMaxMagicule();
    }

    /**
     * Magicule density at a position: the chunk maximum including block modifiers (magic engines lower it).
     * The maximum, not the current value: Tensura only refreshes the current value while a player is near
     * (chunk ticks) and then sets it straight to the maximum, so machines in a force-loaded base would
     * otherwise read a stale number.
     */
    public static double density(Level level, BlockPos pos) {
        return AreaMagiculeHelper.getMaxMagicule(level, pos, true);
    }

    /** Takes magicules out of what the chunk holds now, down to none; Tensura's own refilling brings them back. */
    public static void draw(LevelChunk chunk, double amount) {
        ChunkStorage storage = TensuraStorages.getChunkFrom(chunk);
        if (storage == null || amount <= 0) return;
        storage.setMagicule(Math.max(0, storage.getMagicule() - amount));
        storage.markDirty();
    }

    /** Current magicules in the chunk, without block modifiers. */
    public static double current(LevelChunk chunk) {
        ChunkStorage storage = TensuraStorages.getChunkFrom(chunk);
        return storage == null ? 0 : storage.getMagicule();
    }

    /** Tensura's configured base value for a fresh chunk (the floor we never push below). */
    public static double baseMagicule() {
        return ChunkStorage.CONFIG.baseMagicule;
    }

    /** Tensura's configured ceiling for a chunk. */
    public static double maximumMagicule() {
        return ChunkStorage.CONFIG.maximumMagicule;
    }

    // ---- Kiln recipes (the Alloy Kiln runs Tensura's own melting / mixing data) ----------------------

    /** One kiln melting recipe: {@code input} melts into up to two molten types. */
    public record Melt(Ingredient input, int ticks, ResourceLocation primary, int primaryAmount,
                       ResourceLocation secondary, int secondaryAmount) {
    }

    /** One kiln mixing recipe; an {@code EMPTY} side isn't needed. */
    public record Mix(ResourceLocation left, int leftAmount, ResourceLocation right, int rightAmount, ItemStack output) {
    }

    /** A molten type: magic types (magisteel) fill the right pool, the rest the left. */
    public record Molten(boolean magic, int argb) {
    }

    private static RecipeManager cachedFor;
    private static List<Melt> melts = List.of();
    private static List<Mix> mixes = List.of();

    public static List<Melt> melts(Level level) {
        refresh(level);
        return melts;
    }

    public static List<Mix> mixes(Level level) {
        refresh(level);
        return mixes;
    }

    public static Optional<Molten> molten(Level level, ResourceLocation type) {
        return level.registryAccess().registry(TensuraCustomData.KILN_MOLTEN).flatMap(registry -> registry.stream()
                .filter(m -> m.type().equals(type)).findFirst()
                .map(m -> new Molten(m.magic(), (m.alpha() << 24) | (m.red() << 16) | (m.green() << 8) | m.blue())));
    }

    /** Recipes are re-read whenever the recipe manager changes (it's replaced on /reload). */
    @SuppressWarnings("unchecked")
    private static synchronized void refresh(Level level) {
        RecipeManager manager = level.getRecipeManager();
        if (manager == cachedFor) return;
        RecipeType<KilnMeltingRecipe> meltType = (RecipeType<KilnMeltingRecipe>) BuiltInRegistries.RECIPE_TYPE
                .get(ResourceLocation.fromNamespaceAndPath("tensura", "kiln_melting"));
        RecipeType<KilnMixingRecipe> mixType = (RecipeType<KilnMixingRecipe>) BuiltInRegistries.RECIPE_TYPE
                .get(ResourceLocation.fromNamespaceAndPath("tensura", "kiln_mixing"));
        melts = meltType == null ? List.of() : manager.getAllRecipesFor(meltType).stream().map(RecipeHolder::value)
                .map(r -> new Melt(r.getInput(), r.getSmeltTick(), r.getMoltenType(), r.getMoltenAmount(),
                        r.getSecondaryType(), r.getSecondaryAmount())).toList();
        mixes = mixType == null ? List.of() : manager.getAllRecipesFor(mixType).stream().map(RecipeHolder::value)
                .map(r -> new Mix(r.getLeftInput(), r.getLeftAmount(), r.getRightInput(), r.getRightAmount(), r.getOutput()))
                .toList();
        cachedFor = manager;
    }
}
