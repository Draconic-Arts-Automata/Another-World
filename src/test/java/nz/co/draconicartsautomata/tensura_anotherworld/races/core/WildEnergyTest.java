package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tensura gives a creature without an existence file energy by its health, and spiritual health far below what its race
 * then allows: a wild pixie went mad and died as it appeared.
 */
class WildEnergyTest {
    @Test
    void everyWildRaceHasItsExistenceFile() throws IOException {
        for (String name : List.of("kobold", "pixie", "dryad", "insectar")) {
            Path file = Path.of("src/main/resources/data/tensura_anotherworld/entity_existence/wild_" + name + ".json");
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            assertEquals("tensura_anotherworld:wild_" + name, json.get("type").getAsString());
            assertTrue(json.get("spiritualHealth").getAsDouble() >= 40, name);
            assertTrue(json.get("max_magicule").getAsDouble() > json.get("min_magicule").getAsDouble(), name);
        }
    }
}
