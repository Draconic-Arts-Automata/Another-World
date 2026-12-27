package nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.esicore.cultivation.hall.TaskDef;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * A task of the adventurers' guild, from {@code data/<ns>/guild/task/<id>.json}: esicore's board task ({@link TaskDef}),
 * and what a guild adds. Kinds: {@code kill} and {@code deliver} as there; {@code clear} - {@code count} of the creature
 * {@code target} have settled somewhere near, and all of them have to go; {@code escort} - somebody ({@code target}: who)
 * waits out there to be brought to the guild, and {@code foes} of the creature {@code foe} lie in wait on the way.
 * <pre>{@code
 * { "kind": "escort", "target": "nations:person", "count": 1, "foe": "minecraft:pillager", "foes": 3, "rank": "D",
 *   "reward": { "id": "tensura:silver_coin", "count": 1 } }
 * }</pre>
 *
 * @param rank   the least rank that may take it
 * @param renown what doing it adds to the nation's renown
 * @param weight how often it is posted against the others
 */
public record GuildTask(TaskDef task, GuildRank rank, double renown, int weight, String foe, int foes) {
    private static final List<String> KINDS = List.of("kill", "deliver", "clear", "escort");
    public static final Codec<GuildTask> CODEC = RecordCodecBuilder.<GuildTask>create(i -> i.group(
            TaskDef.MAP_CODEC.forGetter(GuildTask::task),
            GuildRank.CODEC.fieldOf("rank").forGetter(GuildTask::rank),
            Codec.doubleRange(0, 100).optionalFieldOf("renown", 0.5).forGetter(GuildTask::renown),
            Codec.intRange(1, 1000).optionalFieldOf("weight", 10).forGetter(GuildTask::weight),
            Codec.STRING.optionalFieldOf("foe", "").forGetter(GuildTask::foe),
            Codec.intRange(0, 16).optionalFieldOf("foes", 0).forGetter(GuildTask::foes)
    ).apply(i, GuildTask::new)).validate(t -> !KINDS.contains(t.task.kind()) ? DataResult.error(() -> "no such kind of task: " + t.task.kind() + " " + KINDS)
            : t.escort() && t.task.count() != 1 ? DataResult.error(() -> "an escort brings one") : DataResult.success(t));

    public boolean clear() {
        return task.kind().equals("clear");
    }

    public boolean escort() {
        return task.kind().equals("escort");
    }

    /** Whether it is done at a place out there. */
    public boolean trip() {
        return clear() || escort();
    }

    /**
     * What is posted for a day: {@code count} different tasks nobody below rank {@code best} is asked for, a third of them
     * open to anybody. Fewer when there aren't as many.
     */
    public static List<String> roll(Map<String, GuildTask> all, int count, GuildRank best, RandomGenerator random) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            GuildRank most = i < (count + 2) / 3 ? GuildRank.F : best;
            List<String> open = all.keySet().stream().filter(k -> !out.contains(k) && all.get(k).rank.compareTo(most) <= 0).sorted().toList();
            int total = open.stream().mapToInt(k -> all.get(k).weight).sum();
            if (total == 0) continue;
            int roll = random.nextInt(total);
            for (String k : open) {
                roll -= all.get(k).weight;
                if (roll >= 0) continue;
                out.add(k);
                break;
            }
        }
        return out;
    }
}
