package nz.co.draconicartsautomata.tensura_anotherworld.skills.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * One way to an ultimate as the Paths page shows it: what it is, everything it asks (each met or not) and what else
 * there is to know ({@code notes}: what goes into it, one of a group only).
 */
public record UltimatePath(String id, Component name, Component description, List<Need> needs, List<Component> notes) {
    /** What is asked. {@code OWN}: a skill or race of the holder's - having any puts the path within reach. */
    public enum Kind { OWN, EP, MOMENT }

    public record Need(Kind kind, Component label, double have, double need) {
        static final Codec<Need> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.xmap(n -> Kind.values()[Math.floorMod(n, Kind.values().length)], Kind::ordinal).fieldOf("kind").forGetter(Need::kind),
                ComponentSerialization.CODEC.fieldOf("label").forGetter(Need::label),
                Codec.DOUBLE.fieldOf("have").forGetter(Need::have),
                Codec.DOUBLE.fieldOf("need").forGetter(Need::need)).apply(i, Need::new));

        public static Need yes(Kind kind, Component label, boolean met) {
            return new Need(kind, label, met ? 1 : 0, 1);
        }

        public boolean met() {
            return have >= need;
        }

        /** Something counted (EP, mastery): shown with its numbers and a bar. */
        public boolean counted() {
            return need > 1;
        }
    }

    public static final Codec<UltimatePath> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(UltimatePath::id),
            ComponentSerialization.CODEC.fieldOf("name").forGetter(UltimatePath::name),
            ComponentSerialization.CODEC.fieldOf("description").forGetter(UltimatePath::description),
            Need.CODEC.listOf().fieldOf("needs").forGetter(UltimatePath::needs),
            ComponentSerialization.CODEC.listOf().fieldOf("notes").forGetter(UltimatePath::notes)).apply(i, UltimatePath::new));

    public int met() {
        return (int) needs.stream().filter(Need::met).count();
    }

    /** Whether the holder has something of its own toward it: a skill (mastered or not) or the race. */
    public boolean near() {
        return needs.stream().anyMatch(n -> n.kind() == Kind.OWN && n.have() > 0);
    }

    /** Nearest first: those within reach before the rest, the fewest needs missing first; else as given. */
    public static List<UltimatePath> sorted(List<UltimatePath> paths) {
        return paths.stream().sorted(Comparator.<UltimatePath>comparingInt(p -> p.near() ? 0 : 1)
                .thenComparingInt(p -> p.near() ? p.needs().size() - p.met() : 0)).toList();
    }

    /** One line for each ultimate: its first way as given, with every further way among the notes. */
    public static List<UltimatePath> oneEach(List<UltimatePath> paths, Function<UltimatePath, Component> otherWay) {
        Map<String, UltimatePath> out = new LinkedHashMap<>();
        for (UltimatePath p : paths) {
            out.merge(p.id(), p, (first, other) -> {
                List<Component> notes = new ArrayList<>(first.notes());
                notes.add(otherWay.apply(other));
                return new UltimatePath(first.id(), first.name(), first.description(), first.needs(), List.copyOf(notes));
            });
        }
        return List.copyOf(out.values());
    }
}
