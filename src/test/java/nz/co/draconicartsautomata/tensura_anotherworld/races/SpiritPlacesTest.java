package nz.co.draconicartsautomata.tensura_anotherworld.races;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.TrialWaves;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Spirit World's places: each region has one of each, whole drawings, and what they lead to is there. */
class SpiritPlacesTest {
    private static final Path DATA = Path.of("src/main/resources/data/tensura_anotherworld");
    private static final List<String> ELEMENTS = List.of("flame", "water", "wind", "earth", "space", "light", "darkness");

    private static JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(DATA.resolve(path))).getAsJsonObject();
    }

    @Test
    void everyRegionHasEveryPlace() throws IOException {
        for (String kind : List.of("village", "ruin", "trial", "isle")) {
            String set = read("worldgen/structure_set/spirit_" + kind + "s.json").toString();
            for (String element : ELEMENTS) {
                assertTrue(set.contains("\"tensura_anotherworld:spirit_" + kind + "_" + element + "\""), kind + element);
                JsonObject place = read("worldgen/structure/spirit_" + kind + "_" + element + ".json");
                assertEquals(element, place.get("element").getAsString());
                if (place.has("loot")) assertTrue(Files.exists(DATA.resolve("loot_table/" + place.get("loot").getAsString().split(":")[1] + ".json")), kind);
                List<JsonElement> drawn = new ArrayList<>(place.getAsJsonArray("centres").asList());
                if (place.has("houses")) drawn.addAll(place.getAsJsonArray("houses").asList());
                String letters = "";
                for (JsonElement e : drawn) letters += whole(kind + " " + element, e.getAsJsonObject());
                switch (kind) {
                    case "village" -> assertTrue(letters.contains("S") && letters.contains("s"), kind);
                    case "trial" -> assertEquals(1, letters.chars().filter(c -> c == 'X').count(), kind);
                    default -> assertEquals(drawn.size(), letters.chars().filter(c -> c == 'C').count(), "a chest in each " + kind);
                }
            }
        }
        for (String element : ELEMENTS) assertTrue(!read("races/spirit_goods/" + element + ".json").getAsJsonArray("offers").isEmpty(), element);
    }

    /** Even rows, known blocks, and room and a floor for who stands there; returns the letters that mean something. */
    private static String whole(String what, JsonObject layout) {
        JsonObject key = layout.getAsJsonObject("key");
        JsonArray layers = layout.getAsJsonArray("layers");
        StringBuilder out = new StringBuilder();
        int depth = layers.get(0).getAsJsonArray().size(), width = layers.get(0).getAsJsonArray().get(0).getAsString().length();
        for (int y = 0; y < layers.size(); y++) {
            assertEquals(depth, layers.get(y).getAsJsonArray().size(), what);
            for (int z = 0; z < depth; z++) {
                String row = layers.get(y).getAsJsonArray().get(z).getAsString();
                assertEquals(width, row.length(), what);
                for (int x = 0; x < width; x++) {
                    char c = row.charAt(x);
                    if ("SsCX".indexOf(c) >= 0) out.append(c);
                    if (c == 'S' || c == 's') {
                        assertEquals('A', at(layers, x, y + 1, z), what + ": headroom at " + x + "," + z);
                        assertTrue(" ASs".indexOf(at(layers, x, y - 1, z)) < 0, what + ": a floor");
                    } else if (c != ' ') {
                        assertTrue(key.has(String.valueOf(c)), what + ": no block for '" + c + "'");
                    }
                }
            }
        }
        return out.toString();
    }

    private static char at(JsonArray layers, int x, int y, int z) {
        return layers.get(y).getAsJsonArray().get(z).getAsString().charAt(x);
    }

    @Test
    void aTrialGrowsHarder() {
        assertEquals(new TrialWaves(4, 0, 0), TrialWaves.of(1, 1));
        assertEquals(new TrialWaves(4, 0, 0), TrialWaves.of(1, 0), "begun by redstone");
        assertEquals(new TrialWaves(0, 5, 2), TrialWaves.of(3, 3));
        TrialWaves last = TrialWaves.of(3, 1);
        assertEquals(4, last.count());
        assertEquals(3, last.stage(0));
        assertEquals(2, last.stage(3));
    }
}
