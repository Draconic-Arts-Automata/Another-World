package nz.co.draconicartsautomata.tensura_anotherworld.people.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.nations.core.Skills;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * What an otherworlder child who was saved may wake to when it comes of age, from
 * {@code data/<ns>/people/otherworlder_gift/*.json}: a unique skill, and the working skill ({@code talent}) a settlement
 * finds them gifted in; {@code weight} is how often it is drawn against the others.
 * <pre>{@code
 * { "skill": "tensura:healer", "talent": "intellect", "weight": 1 }
 * }</pre>
 */
public record OtherworlderGift(String skill, Skills.Kind talent, int weight) {
    private static final Codec<Skills.Kind> KIND = Codec.STRING.comapFlatMap(s -> Arrays.stream(Skills.Kind.values())
            .filter(k -> name(k).equals(s)).findFirst().map(DataResult::success).orElseGet(() -> DataResult.error(() -> "no such working skill: " + s)), OtherworlderGift::name);
    public static final Codec<OtherworlderGift> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("skill").forGetter(OtherworlderGift::skill),
            KIND.fieldOf("talent").forGetter(OtherworlderGift::talent),
            Codec.intRange(1, 1000).optionalFieldOf("weight", 1).forGetter(OtherworlderGift::weight)).apply(i, OtherworlderGift::new));

    private static String name(Skills.Kind kind) {
        return kind.name().toLowerCase(Locale.ROOT);
    }

    /** One gift, drawn by weight; null when there are none. */
    public static @Nullable OtherworlderGift pick(Collection<OtherworlderGift> gifts, RandomGenerator random) {
        int total = gifts.stream().mapToInt(OtherworlderGift::weight).sum();
        if (total <= 0) return null;
        int roll = random.nextInt(total);
        for (OtherworlderGift g : gifts) {
            roll -= g.weight();
            if (roll < 0) return g;
        }
        return null;
    }
}
