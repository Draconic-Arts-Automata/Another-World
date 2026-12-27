package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

/** A player's soul: the grade reached and the skills locked to survive the next reincarnation. Kept on death. */
public record Soul(int grade, List<String> locked) {
    public static final Soul NEW = new Soul(0, List.of());

    public Soul {
        locked = List.copyOf(locked);
    }

    public static final Codec<Soul> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("grade", 0).forGetter(Soul::grade),
            Codec.STRING.listOf().optionalFieldOf("locked", List.of()).forGetter(Soul::locked)
    ).apply(i, Soul::new));

    public Soul lock(String skill) {
        List<String> next = new ArrayList<>(locked);
        if (!next.contains(skill)) next.add(skill);
        return new Soul(grade, next);
    }

    public Soul unlock(String skill) {
        List<String> next = new ArrayList<>(locked);
        next.remove(skill);
        return new Soul(grade, next);
    }

    public Soul ascended() {
        return new Soul(grade + 1, locked);
    }
}
