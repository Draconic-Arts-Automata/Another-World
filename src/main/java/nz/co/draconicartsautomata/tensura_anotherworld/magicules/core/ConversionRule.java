package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.esicore.codec.EsiCodecs;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * One in-world conversion from {@code data/<ns>/magicules/conversion/*.json}: in a chunk that holds {@code min_density}
 * magicules or more, a {@code from} block absorbs them and becomes {@code to} once it has taken in {@code absorbs}
 * (see {@link Absorption}). Below that density it absorbs nothing and keeps what it has.
 * {@code requires_adjacent} limits it to blocks touching a matching block.
 * <pre>{@code
 * { "from": "minecraft:raw_iron_block", "to": "tensura:magic_ore_block", "min_density": 5000, "absorbs": 6000 }
 * }</pre>
 */
public record ConversionRule(BlockMatch from, ResourceLocation to, double minDensity, double absorbs,
                             Optional<BlockMatch> requiresAdjacent) {
    public static final Codec<ConversionRule> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockMatch.CODEC.fieldOf("from").forGetter(ConversionRule::from),
            ResourceLocation.CODEC.fieldOf("to").forGetter(ConversionRule::to),
            EsiCodecs.NON_NEGATIVE_DOUBLE.fieldOf("min_density").forGetter(ConversionRule::minDensity),
            EsiCodecs.NON_NEGATIVE_DOUBLE.fieldOf("absorbs").forGetter(ConversionRule::absorbs),
            BlockMatch.CODEC.optionalFieldOf("requires_adjacent").forGetter(ConversionRule::requiresAdjacent)
    ).apply(i, ConversionRule::new));

    /** Whether a block absorbs magicules where the land holds this many. */
    public boolean absorbsAt(double density) {
        return density >= minDensity;
    }

    /** The target block, if it's registered (a missing mod makes the rule a no-op). */
    public Optional<Block> target() {
        return BuiltInRegistries.BLOCK.getOptional(to);
    }

    /** A block id, or a block tag written {@code #ns:path}. */
    public record BlockMatch(ResourceLocation id, boolean tag) {
        public static final Codec<BlockMatch> CODEC = Codec.STRING.comapFlatMap(BlockMatch::parse, BlockMatch::toString);

        static DataResult<BlockMatch> parse(String s) {
            boolean tag = s.startsWith("#");
            ResourceLocation id = ResourceLocation.tryParse(tag ? s.substring(1) : s);
            return id == null ? DataResult.error(() -> "not a block id or #tag: " + s) : DataResult.success(new BlockMatch(id, tag));
        }

        public boolean matches(BlockState state) {
            return tag ? state.is(TagKey.create(Registries.BLOCK, id)) : BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);
        }

        /** Every block it names; none if the mod that has it is missing. */
        public Stream<Block> blocks() {
            if (!tag) return BuiltInRegistries.BLOCK.getOptional(id).stream();
            return StreamSupport.stream(BuiltInRegistries.BLOCK.getTagOrEmpty(TagKey.create(Registries.BLOCK, id)).spliterator(), false).map(Holder::value);
        }

        @Override
        public String toString() {
            return (tag ? "#" : "") + id;
        }
    }
}
