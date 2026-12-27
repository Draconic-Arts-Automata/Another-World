package nz.co.draconicartsautomata.tensura_anotherworld.story.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** How far one player is in the story. */
public final class StoryState {
    public static final Codec<StoryState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("beat", "").forGetter(s -> s.beat),
            Codec.STRING.listOf().optionalFieldOf("flags", List.of()).forGetter(s -> new ArrayList<>(s.flags)),
            Codec.STRING.listOf().optionalFieldOf("held", List.of()).forGetter(s -> new ArrayList<>(s.held)),
            Codec.INT.optionalFieldOf("wait", 0).forGetter(s -> s.wait)
    ).apply(i, StoryState::new));

    /** The beat being played; empty before the first look at the story. */
    public String beat;
    /** What the player chose, and what is under way. */
    public final Set<String> flags;
    /** Every goal of the story ever reached, also ahead of its beat. */
    public final Set<String> held;
    /** Seconds until the next person comes. */
    public int wait;

    public StoryState() {
        this("", List.of(), List.of(), 0);
    }

    private StoryState(String beat, List<String> flags, List<String> held, int wait) {
        this.beat = beat;
        this.flags = new LinkedHashSet<>(flags);
        this.held = new LinkedHashSet<>(held);
        this.wait = wait;
    }
}
