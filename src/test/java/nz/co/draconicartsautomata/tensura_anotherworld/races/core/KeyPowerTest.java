package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyPowerTest {
    private static final KeyPower HOWL = new KeyPower(45, 15, 16, 1, 0.5);

    @Test
    void laterStagesReachFurtherAndLastLonger() {
        assertEquals(HOWL, HOWL.at(1));
        assertEquals(new KeyPower(45, 22.5, 24, 1, 0.5), HOWL.at(2));
    }

    @Test
    void restsForItsCooldown() {
        assertEquals(0, HOWL.resting(0, 5000), "never used");
        assertEquals(45, HOWL.resting(5000, 5000));
        assertEquals(1, HOWL.resting(5000, 5000 + 44 * 20 + 1));
        assertEquals(0, HOWL.resting(5000, 5000 + 45 * 20));
        assertEquals(0, HOWL.resting(5000, 100), "a world whose time was set back");
    }

    @Test
    void everyAbilityHasItsNumbers() throws IOException {
        Path dir = Path.of("src/main/resources/data/tensura_anotherworld/races/ability");
        Set<String> names;
        try (Stream<Path> s = Files.list(dir)) {
            names = s.map(f -> f.getFileName().toString().replace(".json", "")).collect(Collectors.toSet());
        }
        // the enum itself needs the game to load: read as text
        String spec = Files.readString(Path.of("src/main/java/nz/co/draconicartsautomata/tensura_anotherworld/races/race/Spec.java"));
        String[] constants = spec.substring(spec.indexOf("SHELL(false)"), spec.indexOf("LEAP(true)") + 10).split(",\\s*");
        assertEquals(12, constants.length);
        for (String c : constants) {
            String name = c.substring(0, c.indexOf('(')).toLowerCase(java.util.Locale.ROOT);
            assertTrue(names.contains(name), name);
            KeyPower.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(dir.resolve(name + ".json")))).getOrThrow();
        }
    }
}
