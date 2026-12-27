package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What a wild creature becomes that lives in dense magicules for long, from {@code data/<ns>/magicules/evolution/*.json}.
 *
 * @param minDensity the least density at which it does; 0: the one at which monsters change at all
 */
public record Evolution(String from, String to, double minDensity) {
    public static final Codec<Evolution> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("from").forGetter(Evolution::from),
            Codec.STRING.fieldOf("to").forGetter(Evolution::to),
            Codec.DOUBLE.optionalFieldOf("min_density", 0.0).forGetter(Evolution::minDensity)).apply(i, Evolution::new));
}
