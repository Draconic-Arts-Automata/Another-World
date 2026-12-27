package nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.core;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuildTest {
    private static final List<Integer> STEPS = List.of(5, 15, 40, 100, 250);

    private static Map<String, GuildTask> shipped() throws IOException {
        Map<String, GuildTask> out = new TreeMap<>();
        try (Stream<Path> s = Files.list(Path.of("src/main/resources/data/tensura_anotherworld/guild/task"))) {
            for (Path f : s.toList()) {
                var read = GuildTask.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(f)));
                assertTrue(read.isSuccess(), f + ": " + read.error().map(e -> e.message()).orElse(""));
                out.put(f.getFileName().toString(), read.getOrThrow());
            }
        }
        return out;
    }

    @Test
    void ranksComeWithTasksDone() {
        assertEquals(GuildRank.F, GuildRank.of(4, STEPS));
        assertEquals(GuildRank.E, GuildRank.of(5, STEPS));
        assertEquals(GuildRank.B, GuildRank.of(249, STEPS));
        assertEquals(GuildRank.A, GuildRank.of(1000, STEPS));
        assertEquals(1, GuildRank.toNext(4, STEPS));
        assertEquals(10, GuildRank.toNext(5, STEPS));
        assertEquals(0, GuildRank.toNext(250, STEPS));
        assertEquals(GuildRank.E, GuildRank.of(1000, List.of(5)), "fewer steps, fewer ranks");
    }

    @Test
    void everyRankHasTasks() throws IOException {
        for (GuildRank r : GuildRank.values()) assertTrue(shipped().values().stream().filter(t -> t.rank() == r).count() >= 3, r.name());
    }

    @Test
    void aDayHasDifferentTasksOfTheRightRanks() throws IOException {
        Map<String, GuildTask> all = shipped();
        for (int seed = 0; seed < 200; seed++) {
            List<String> day = GuildTask.roll(all, 6, GuildRank.C, new Random(seed));
            assertEquals(6, new HashSet<>(day).size());
            assertTrue(day.stream().allMatch(k -> all.get(k).rank().compareTo(GuildRank.C) <= 0));
            assertTrue(day.stream().filter(k -> all.get(k).rank() == GuildRank.F).count() >= 2);
        }
        assertEquals(8, GuildTask.roll(all, 20, GuildRank.F, new Random(1)).size(), "no more than there are");
    }

    @Test
    void refusesNonsense() {
        String task = "{\"kind\":\"%s\",\"target\":\"a:b\",\"count\":%s,\"rank\":\"%s\",\"reward\":{\"id\":\"a:c\",\"count\":1}}";
        assertTrue(GuildTask.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(task.formatted("kill", 2, "F"))).isSuccess());
        assertTrue(GuildTask.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(task.formatted("dance", 2, "F"))).isError());
        assertTrue(GuildTask.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(task.formatted("escort", 2, "F"))).isError());
        assertTrue(GuildTask.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(task.formatted("kill", 2, "S"))).isError());
    }
}
