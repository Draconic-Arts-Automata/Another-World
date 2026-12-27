package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * What a player has done in labyrinths, by whose they are; {@code home}: where they came in from, while they are inside.
 */
record Progress(Map<UUID, In> in, Optional<GlobalPos> home) {
    static final Progress NEW = new Progress(Map.of(), Optional.empty());

    /**
     * @param passed the deepest floor ever passed
     * @param day    the day the others are of
     * @param opened floors whose chests were filled for them today, a bit each
     * @param prized guardians they had a prize for today
     */
    record In(int passed, long day, long opened, long prized) {
        static final In NEW = new In(0, -1, 0, 0);
        static final Codec<In> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("passed").forGetter(In::passed), Codec.LONG.fieldOf("day").forGetter(In::day),
                Codec.LONG.fieldOf("opened").forGetter(In::opened), Codec.LONG.fieldOf("prized").forGetter(In::prized)).apply(i, In::new));

        boolean opened(int floor) {
            return (opened & bit(floor)) != 0;
        }

        boolean prized(int floor) {
            return (prized & bit(floor)) != 0;
        }

        In open(int floor) {
            return new In(passed, day, opened | bit(floor), prized);
        }

        In pass(int floor) {
            return new In(Math.max(passed, floor), day, opened, prized | bit(floor));
        }

        private static long bit(int floor) {
            return 1L << (floor - 1 & 63);
        }
    }

    static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, In.CODEC).fieldOf("in").forGetter(Progress::in),
            GlobalPos.CODEC.optionalFieldOf("home").forGetter(Progress::home)).apply(i, Progress::new));

    /** Theirs in one labyrinth, as of {@code day}. */
    In of(UUID owner, long day) {
        In at = in.getOrDefault(owner, In.NEW);
        return at.day == day ? at : new In(at.passed, day, 0, 0);
    }

    Progress with(UUID owner, In now) {
        Map<UUID, In> all = new HashMap<>(in);
        all.put(owner, now);
        return new Progress(Map.copyOf(all), home);
    }

    Progress from(Optional<GlobalPos> where) {
        return new Progress(in, where);
    }
}
