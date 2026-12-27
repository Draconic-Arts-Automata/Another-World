package nz.co.draconicartsautomata.tensura_anotherworld.races;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every race body has all it takes: a model that armour fits, a texture, a name and a form; and no race has two bodies. */
class BodiesTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final Path ASSETS = RES.resolve("assets/tensura_anotherworld");
    private static final Path FORMS = RES.resolve("data/tensura_anotherworld/forms");

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static Set<String> bodies() throws IOException {
        Matcher m = Pattern.compile("body\\(\"(\\w+)\"").matcher(Files.readString(
                Path.of("src/main/java/nz/co/draconicartsautomata/tensura_anotherworld/races/registry/RacesEntities.java")));
        Set<String> out = new TreeSet<>();
        while (m.find()) out.add(m.group(1));
        assertTrue(out.size() >= 18, out.toString());
        return out;
    }

    @Test
    void everyBodyIsComplete() throws IOException {
        JsonObject lang = json(ASSETS.resolve("lang/en_us.json"));
        for (String body : bodies()) {
            JsonObject armor = json(ASSETS.resolve("geometry/" + body + ".json")).getAsJsonObject("armor");
            assertEquals(Set.of("head", "body", "right_arm", "left_arm", "right_leg", "left_leg"), armor.keySet(), body);
            for (var part : armor.entrySet()) {
                var box = part.getValue().getAsJsonArray();
                for (int i = 0; i < 3; i++) assertTrue(box.get(i + 3).getAsDouble() > box.get(i).getAsDouble(), body + " " + part.getKey());
            }
            assertTrue(Files.exists(ASSETS.resolve("textures/entity/" + body + ".png")), body);
            assertTrue(lang.has("entity.tensura_anotherworld." + body), body);
            assertEquals("tensura_anotherworld:" + body, json(FORMS.resolve("form/" + body + ".json")).get("entity").getAsString());
        }
    }

    @Test
    void aRaceHasOneBodyAndItsFormsExist() throws IOException {
        Set<String> seen = new HashSet<>();
        try (Stream<Path> files = Files.list(FORMS.resolve("race"))) {
            for (Path file : files.toList()) {
                JsonObject rule = json(file);
                for (JsonElement race : rule.getAsJsonArray("races")) assertTrue(seen.add(race.getAsString()), race + " in " + file);
                for (String key : new String[]{"form", "human_form"}) {
                    if (!rule.has(key)) continue;
                    String name = rule.get(key).getAsString().split(":")[1].replace("{kin}", "wolf");
                    assertTrue(Files.exists(FORMS.resolve("form/" + name + ".json")), file + " " + name);
                }
            }
        }
    }
}
