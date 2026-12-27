package nz.co.draconicartsautomata.tensura_anotherworld.skills.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * A mineral Deus Ex Machina can make, from {@code data/<ns>/skills/mineral/*.json}: its place in the list, what one
 * block of it costs (times the ability's base cost) and its ores - the first whose blocks exist is the one made, so a
 * metal several mods add is one entry, and a mineral of a missing mod is left out.
 * <pre>{@code
 * { "order": 60, "cost": 1.5, "ores": [ { "stone": "alltheores:osmium_ore", "deepslate": "alltheores:deepslate_osmium_ore" } ] }
 * }</pre>
 */
public record Mineral(int order, double cost, List<Ore> ores) {
    /** An ore block, and the one it is in deepslate (none: the same). */
    public record Ore(ResourceLocation stone, Optional<ResourceLocation> deepslate) {
        static final Codec<Ore> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("stone").forGetter(Ore::stone),
                ResourceLocation.CODEC.optionalFieldOf("deepslate").forGetter(Ore::deepslate)
        ).apply(i, Ore::new));

        public ResourceLocation in(boolean deep) {
            return deep ? deepslate.orElse(stone) : stone;
        }
    }

    public static final Codec<Mineral> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("order", 1000).forGetter(Mineral::order),
            Codec.doubleRange(0, 1000).fieldOf("cost").forGetter(Mineral::cost),
            Ore.CODEC.listOf().fieldOf("ores").forGetter(Mineral::ores)
    ).apply(i, Mineral::new));

    /** The first ore whose blocks exist. */
    public Optional<Ore> made(Predicate<ResourceLocation> exists) {
        return ores.stream().filter(o -> exists.test(o.stone()) && o.deepslate().map(exists::test).orElse(true)).findFirst();
    }

    /** Whether a block is one of this mineral's ores, whichever mod it is from. */
    public boolean is(ResourceLocation block) {
        return ores.stream().anyMatch(o -> o.stone().equals(block) || o.deepslate().filter(block::equals).isPresent());
    }
}
