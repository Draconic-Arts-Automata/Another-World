package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2DoubleMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;

import java.util.List;

/**
 * What the blocks of one chunk have absorbed: magicules by block position. A block turns once it holds as much as its
 * {@link ConversionRule} asks; how long that takes follows from how much there is to draw and how many draw on it.
 * Stored as a chunk data attachment.
 */
public final class Absorption {
    private static final Codec<Pair<Long, Double>> ENTRY = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("pos").forGetter(Pair::getFirst),
            Codec.DOUBLE.fieldOf("held").forGetter(Pair::getSecond)).apply(i, Pair::of));

    public static final Codec<Absorption> CODEC = ENTRY.listOf().xmap(entries -> {
        Absorption out = new Absorption();
        entries.forEach(e -> out.put(e.getFirst(), e.getSecond()));
        return out;
    }, a -> a.held.long2DoubleEntrySet().stream().map(e -> Pair.of(e.getLongKey(), e.getDoubleValue())).toList());

    private Long2DoubleOpenHashMap held = new Long2DoubleOpenHashMap();

    public double held(long pos) {
        return held.get(pos);
    }

    public void put(long pos, double magicules) {
        if (magicules > 0) held.put(pos, magicules);
        else held.remove(pos);
    }

    public boolean isEmpty() {
        return held.isEmpty();
    }

    /** Forgets every position not among {@code kept}: blocks that were dug up or have turned. */
    public void keep(List<Long> kept) {
        if (held.isEmpty()) return;
        Long2DoubleOpenHashMap next = new Long2DoubleOpenHashMap();
        for (long pos : kept) {
            double value = held.get(pos);
            if (value > 0) next.put(pos, value);
        }
        held = next;
    }

    public Long2DoubleMap all() {
        return held;
    }

    /**
     * What each of {@code blocks} draws in {@code seconds} from a chunk that holds {@code load}: its own share of the
     * load a second, or an equal part of what the whole chunk gives where many draw at once.
     */
    public static double drawn(double load, int blocks, double seconds, double blockShare, double chunkShare) {
        if (blocks <= 0 || load <= 0) return 0;
        return load * Math.min(blockShare, chunkShare / blocks) * seconds;
    }
}
