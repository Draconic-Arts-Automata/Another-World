package nz.co.draconicartsautomata.tensura_anotherworld.hell;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Hell's data stands on its own: its dimension type and everything that grows in its biomes is ours, not Tensura's. */
class HellDataTest {
   private static final Path DATA = Path.of("src/main/resources/data");

   private static JsonObject read(String path) throws IOException {
      return JsonParser.parseString(Files.readString(DATA.resolve(path))).getAsJsonObject();
   }

   private static String file(String id, String folder) {
      String[] parts = id.split(":");
      return parts[0] + "/" + folder + "/" + parts[1] + ".json";
   }

   @Test
   void theDimensionTypeIsOursAndFitsTheTerrain() throws IOException {
      JsonObject hell = read("tensura/dimension/hell.json");
      assertEquals("tensura_anotherworld:hell", hell.get("type").getAsString());
      assertFalse(Files.exists(DATA.resolve("tensura/dimension_type/hell.json")));
      JsonObject type = read("tensura_anotherworld/dimension_type/hell.json");
      JsonObject noise = read(file(hell.getAsJsonObject("generator").get("settings").getAsString(), "worldgen/noise_settings")).getAsJsonObject("noise");
      assertEquals(noise.get("min_y").getAsInt(), type.get("min_y").getAsInt());
      assertEquals(noise.get("height").getAsInt(), type.get("height").getAsInt());
      assertEquals(320, type.get("logical_height").getAsInt());
   }

   @Test
   void everyBiomeIsWholeAndUsesOurFeatures() throws IOException {
      Set<String> biomes = new HashSet<>();
      for (JsonElement e : read("tensura/dimension/hell.json").getAsJsonObject("generator").getAsJsonObject("biome_source").getAsJsonArray("biomes")) {
         biomes.add(e.getAsJsonObject().get("biome").getAsString());
      }
      assertEquals(10, biomes.size());
      for (String id : biomes) {
         JsonObject biome = read(file(id, "worldgen/biome"));
         for (JsonElement step : biome.getAsJsonArray("features")) {
            for (JsonElement feature : step.getAsJsonArray()) {
               assertTrue(feature.getAsString().startsWith("tensura_anotherworld:"), id + " " + feature);
               assertTrue(Files.exists(DATA.resolve(file(feature.getAsString(), "worldgen/placed_feature"))), id + " " + feature);
            }
         }
         JsonObject costs = biome.getAsJsonObject("spawn_costs");
         Set<String> monsters = new HashSet<>();
         for (JsonElement e : biome.getAsJsonObject("spawners").getAsJsonArray("monster")) {
            JsonObject spawn = e.getAsJsonObject();
            assertTrue(monsters.add(spawn.get("type").getAsString()), id + " lists a monster twice");
            assertTrue(spawn.get("minCount").getAsInt() <= spawn.get("maxCount").getAsInt(), id);
         }
         assertEquals(monsters, costs.keySet(), id + ": a monster without a cost would fill the domain");
         assertTrue(monsters.contains("tensura:lesser_daemon"), id);
      }
   }
}
