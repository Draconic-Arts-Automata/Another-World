package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Optional;

/**
 * The race a creature without a Tensura race stands for, from {@code data/<ns>/subordinates/creature/*.json}: one race
 * per stage of its naming evolution (a goblin named into a hobgoblin), the last for every stage beyond.
 * <pre>{@code
 * { "entity": "tensura:goblin", "races": ["tensura:goblin", "tensura:hobgoblin"] }
 * }</pre>
 */
public record CreatureRace(String entity, List<String> races) {
    public static final Codec<CreatureRace> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("entity").forGetter(CreatureRace::entity),
            Codec.STRING.listOf().fieldOf("races").forGetter(CreatureRace::races)
    ).apply(i, CreatureRace::new));

    /** The race at evolution stage {@code stage}. */
    public Optional<String> at(int stage) {
        return races.isEmpty() ? Optional.empty() : Optional.of(races.get(Math.max(0, Math.min(stage, races.size() - 1))));
    }
}
