package nz.co.draconicartsautomata.tensura_anotherworld.magicules.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * Magicule Infuser recipe: one {@code input} becomes {@code result} after {@code time} ticks at the
 * reference density (faster in denser areas, slower in thin ones), and only where the density is at least
 * {@code min_density} - the lore thresholds: 5,000 for raw iron to magic ore, 40,000 for magic ore to magisteel ore.
 * A conversion, never a multiplication.
 * <pre>{@code
 * { "type": "tensura_anotherworld:infusion", "input": {"tag": "c:raw_materials/iron"},
 *   "result": {"id": "tensura:magic_ore_shard"}, "time": 1200, "min_density": 5000 }
 * }</pre>
 */
public record InfusionRecipe(Ingredient input, ItemStack result, int time, double minDensity) implements Recipe<SingleRecipeInput> {
    @Override
    public boolean matches(SingleRecipeInput in, Level level) {
        return input.test(in.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput in, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, input);
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(ModRegistries.INFUSER_ITEM.get());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRegistries.INFUSION_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRegistries.INFUSION.get();
    }

    public static final class Serializer implements RecipeSerializer<InfusionRecipe> {
        private static final MapCodec<InfusionRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(InfusionRecipe::input),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(InfusionRecipe::result),
                ExtraCodecs.POSITIVE_INT.fieldOf("time").forGetter(InfusionRecipe::time),
                Codec.doubleRange(0, Double.MAX_VALUE).optionalFieldOf("min_density", 0.0).forGetter(InfusionRecipe::minDensity)
        ).apply(i, InfusionRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, InfusionRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, InfusionRecipe::input,
                ItemStack.STREAM_CODEC, InfusionRecipe::result,
                ByteBufCodecs.VAR_INT, InfusionRecipe::time,
                ByteBufCodecs.DOUBLE, InfusionRecipe::minDensity,
                InfusionRecipe::new);

        @Override
        public MapCodec<InfusionRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, InfusionRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
