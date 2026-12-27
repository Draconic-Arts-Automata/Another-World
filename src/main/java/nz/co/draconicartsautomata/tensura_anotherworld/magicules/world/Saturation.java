package nz.co.draconicartsautomata.tensura_anotherworld.magicules.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What this mod has added to a chunk's base maximum ({@code offset}) and when it last updated it
 * ({@code lastUpdate}, game time) - so time spent unloaded still counts as decay when it loads again.
 * Stored as a chunk data attachment.
 */
public record Saturation(double offset, long lastUpdate) {
    public static final Saturation NONE = new Saturation(0, 0);

    public static final Codec<Saturation> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("offset").forGetter(Saturation::offset),
            Codec.LONG.fieldOf("last_update").forGetter(Saturation::lastUpdate)
    ).apply(i, Saturation::new));
}
