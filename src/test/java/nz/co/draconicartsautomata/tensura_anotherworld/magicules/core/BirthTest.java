package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BirthTest {
    private static final List<Birth> KINDS = List.of(new Birth("low", 15_000, 3, 1, false), new Birth("high", 45_000, 1, 1, false));

    @Test
    void onlyWhatThePlaceIsDenseEnoughForForms() {
        assertEquals(Optional.empty(), Birth.pick(KINDS, 14_999, new Random(1)));
        Set<String> seen = new HashSet<>();
        Random random = new Random(1);
        for (int i = 0; i < 200; i++) Birth.pick(KINDS, 20_000, random).ifPresent(b -> seen.add(b.entity()));
        assertEquals(Set.of("low"), seen);
        for (int i = 0; i < 200; i++) Birth.pick(KINDS, 50_000, random).ifPresent(b -> seen.add(b.entity()));
        assertEquals(Set.of("low", "high"), seen);
    }

    @Test
    void denserPlacesHoldMoreUpToTheMost() {
        assertEquals(0, Birth.room(14_000, 15_000, 30));
        assertEquals(10, Birth.room(15_000, 15_000, 30));
        assertEquals(30, Birth.room(45_000, 15_000, 30));
        assertEquals(30, Birth.room(1_000_000, 15_000, 30));
    }

    @Test
    void whatPlayersAddDoesNotCount() {
        assertEquals(500, Birth.density(50_500, 50_000, 0));
        assertEquals(30_500, Birth.density(50_500, 50_000, 30_000));
        assertEquals(50_500, Birth.density(50_500, 50_000, 50_000));
        assertEquals(20_000, Birth.density(20_000, 0, 10), "never more than there is");
    }

    @Test
    void aLabyrinthIsUpToThreeTimesAsFull() {
        assertEquals(1, Birth.fuller(500, 15_000));
        assertEquals(1, Birth.fuller(15_000, 15_000));
        assertEquals(2, Birth.fuller(37_500, 15_000));
        assertEquals(3, Birth.fuller(500_000, 15_000));
    }

    @Test
    void shippedDataParsesAndNoCreatureHasTwoNextForms() throws IOException {
        Path data = Path.of("src/main/resources/data/tensura_anotherworld/magicules");
        List<Birth> births = all(data.resolve("birth"), Birth.CODEC);
        assertTrue(births.stream().anyMatch(b -> b.minDensity() <= 15_000), "something forms at the least density");
        List<Evolution> evolutions = all(data.resolve("evolution"), Evolution.CODEC);
        Set<String> from = new HashSet<>();
        for (Evolution e : evolutions) {
            assertTrue(from.add(e.from()), e.from());
            assertNotEquals(e.from(), e.to());
        }
    }

    private static <T> List<T> all(Path dir, Codec<T> codec) throws IOException {
        List<T> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.sorted().toList()) out.add(codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(f))).getOrThrow());
        }
        assertTrue(!out.isEmpty(), dir.toString());
        return out;
    }
}
