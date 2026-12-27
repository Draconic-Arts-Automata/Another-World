package nz.co.draconicartsautomata.tensura_anotherworld.people.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The hamlets' drawn buildings ({@code worldgen/structure/hamlet_*.json}): even drawings, no unknown block, room for the people. */
class HamletLayoutsTest {
    private static final Path DATA = Path.of("src/main/resources/data/tensura_anotherworld");
    private static final List<String> PEOPLES = List.of("beastfolk", "dwarf", "elf", "goblin", "human", "lizardman", "ogre", "orc");

    private static JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(DATA.resolve(path))).getAsJsonObject();
    }

    @Test
    void everyPeopleHasAHamletThatIsPlacedAndKnown() throws IOException {
        String set = read("worldgen/structure_set/hamlets.json").toString(), tag = read("tags/worldgen/structure/hamlets.json").toString();
        for (String people : PEOPLES) {
            String id = "\"tensura_anotherworld:hamlet_" + people + "\"";
            assertTrue(set.contains(id) && tag.contains(id), people);
            assertTrue(Files.exists(DATA.resolve("people/race/" + people + ".json")), people);
            assertTrue(!read("tags/worldgen/biome/has_structure/hamlet_" + people + ".json").getAsJsonArray("values").isEmpty(), people);
        }
    }

    @Test
    void theDrawingsAreWhole() throws IOException {
        for (String people : PEOPLES) {
            JsonObject hamlet = read("worldgen/structure/hamlet_" + people + ".json");
            check(people + " centre", hamlet.getAsJsonObject("centre"), false);
            for (JsonElement house : hamlet.getAsJsonArray("houses")) check(people + " house", house.getAsJsonObject(), true);
        }
    }

    private static void check(String what, JsonObject layout, boolean home) {
        JsonObject key = layout.getAsJsonObject("key");
        JsonArray layers = layout.getAsJsonArray("layers");
        int adults = 0;
        for (int y = 0; y < layers.size(); y++) {
            JsonArray rows = layers.get(y).getAsJsonArray();
            assertEquals(layers.get(0).getAsJsonArray().size(), rows.size(), what + ": rows of layer " + y);
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z).getAsString();
                assertEquals(layers.get(0).getAsJsonArray().get(0).getAsString().length(), row.length(), what + ": layer " + y + " row " + z);
                for (int x = 0; x < row.length(); x++) {
                    char c = row.charAt(x);
                    if (c == 'S' || c == 's') {
                        if (c == 'S') adults++;
                        assertEquals('A', at(layers, x, y + 1, z), what + ": headroom at " + x + "," + z);
                        assertTrue(" ASs".indexOf(at(layers, x, y - 1, z)) < 0, what + ": a floor at " + x + "," + z);
                    } else if (c != ' ') {
                        assertTrue(key.has(String.valueOf(c)), what + ": no block for '" + c + "'");
                    }
                }
            }
        }
        if (home) assertEquals(2, adults, what + ": a couple");
    }

    private static char at(JsonArray layers, int x, int y, int z) {
        return layers.get(y).getAsJsonArray().get(z).getAsString().charAt(x);
    }
}
