package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * A low monster that dense magicules bring forth, from {@code data/<ns>/magicules/birth/*.json}.
 *
 * @param entity     what is born
 * @param minDensity the least density it forms at
 * @param weight     how often, against the others that form there
 * @param group      the most born together
 * @param dark       only where the sun doesn't reach it (it would burn)
 */
public record Birth(String entity, double minDensity, int weight, int group, boolean dark) {
    public static final Codec<Birth> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("entity").forGetter(Birth::entity),
            Codec.DOUBLE.fieldOf("min_density").forGetter(Birth::minDensity),
            Codec.intRange(1, 1000).optionalFieldOf("weight", 10).forGetter(Birth::weight),
            Codec.intRange(1, 8).optionalFieldOf("group", 1).forGetter(Birth::group),
            Codec.BOOL.optionalFieldOf("dark", false).forGetter(Birth::dark)).apply(i, Birth::new));

    /** One of the kinds that form at {@code density}, by weight. */
    public static Optional<Birth> pick(Collection<Birth> all, double density, Random random) {
        List<Birth> here = all.stream().filter(b -> density >= b.minDensity).toList();
        if (here.isEmpty()) return Optional.empty();
        int at = random.nextInt(here.stream().mapToInt(Birth::weight).sum());
        for (Birth b : here) if ((at -= b.weight) < 0) return Optional.of(b);
        return Optional.empty();
    }

    /** How many born monsters may live around a player: a third of {@code most} at the least density, all of them at three times that. */
    public static int room(double density, double least, int most) {
        return density < least ? 0 : (int) Math.ceil(most * Math.min(1, density / (3 * Math.max(1, least))));
    }

    /**
     * The density that counts for births: players' own share is left out, so that a strong player's surroundings don't
     * fill with monsters.
     *
     * @param density   what the place has
     * @param creatures how much of it all creatures added
     * @param others    how much of it they would have added without the players
     */
    public static double density(double density, double creatures, double others) {
        return density - Math.max(0, creatures - others);
    }

    /** How much fuller magicules make a labyrinth: 1 (as it is by itself) up to {@code least}, 3 from four times that. */
    public static double fuller(double density, double least) {
        return 1 + 2 * Math.max(0, Math.min(1, (density - least) / (3 * Math.max(1, least))));
    }
}
