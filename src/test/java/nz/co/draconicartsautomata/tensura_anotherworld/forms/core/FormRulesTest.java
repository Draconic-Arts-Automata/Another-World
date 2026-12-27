package nz.co.draconicartsautomata.tensura_anotherworld.forms.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormRulesTest {
    private static final List<FormRules.RaceForm> RACES = List.of(
            new FormRules.RaceForm(List.of("tensura:goblin", "tensura:hobgoblin"), "tensura_anotherworld:goblin", Optional.of("tensura_anotherworld:human"), Optional.empty()),
            new FormRules.RaceForm(List.of("tensura:orc"), "tensura_anotherworld:orc", Optional.empty(), Optional.empty()),
            new FormRules.RaceForm(List.of("tensura:beastfolk"), "x:{kin}_lycanthrope", Optional.empty(), Optional.empty()));
    private static final List<FormRules.TransformForm> TRANSFORMS = List.of(
            new FormRules.TransformForm("tensura:bats_mode", "tensura_anotherworld:bat"));

    private static Optional<String> resolve(Optional<String> forced, List<String> effects, String race, boolean human) {
        return shifted(forced, effects, Optional.empty(), race, human);
    }

    private static Optional<String> shifted(Optional<String> forced, List<String> effects, Optional<String> shift, String race, boolean human) {
        return FormRules.resolve(forced, effects, shift, Optional.ofNullable(race), human, Optional.empty(), RACES, TRANSFORMS);
    }

    @Test
    void aBeastfolkIsOfOneAnimal() {
        List<FormRules.TransformForm> beast = List.of(new FormRules.TransformForm("tensura:beast_transformation", "x:beast_{kin}"));
        Optional<String> folk = Optional.of("tensura:beastfolk"), none = Optional.empty(), bear = Optional.of("bear");
        List<String> changed = List.of("tensura:beast_transformation");
        assertEquals(none, FormRules.resolve(none, List.of(), none, folk, false, none, RACES, beast), "not chosen: like anyone");
        assertEquals(Optional.of("x:bear_lycanthrope"), FormRules.resolve(none, List.of(), none, folk, false, bear, RACES, beast));
        assertEquals(Optional.of("x:beast_bear"), FormRules.resolve(none, changed, none, folk, false, bear, RACES, beast));
        assertEquals(Optional.of("x:beast_wolf"), FormRules.resolve(none, changed, none, folk, false, none, RACES, beast), "a wolf until chosen");
        assertEquals(true, FormRules.choosesKin(none, folk, List.of(), RACES, beast));
        assertEquals(false, FormRules.choosesKin(bear, folk, changed, RACES, beast));
        assertEquals(true, FormRules.choosesKin(none, Optional.of("tensura:orc"), changed, RACES, beast));
        assertEquals(false, FormRules.choosesKin(none, Optional.of("tensura:orc"), List.of(), RACES, beast));
    }

    /** Every form our data names is there, with its look's model or its body's. */
    @Test
    void everyFormIsThere() throws IOException {
        Path res = Path.of("src/main/resources"), data = res.resolve("data/tensura_anotherworld/forms"), models = res.resolve("assets/tensura_anotherworld/geometry");
        for (String dir : List.of("race", "transformation")) {
            for (JsonObject o : all(data.resolve(dir))) {
                for (String kin : FormRules.KIN) {
                    String form = o.get("form").getAsString().replace(FormRules.KIN_SLOT, kin);
                    assertTrue(Files.exists(data.resolve("form/" + form.substring(form.indexOf(':') + 1) + ".json")), form);
                }
            }
        }
        for (JsonObject o : all(data.resolve("form"))) {
            if (o.has("look")) assertTrue(Files.exists(models.resolve("look/" + o.get("look").getAsString().split(":")[1] + ".json")), o.toString());
            if (o.has("entity") && o.get("entity").getAsString().startsWith("tensura_anotherworld:"))
                assertTrue(Files.exists(models.resolve(o.get("entity").getAsString().split(":")[1] + ".json")), o.toString());
        }
    }

    private static List<JsonObject> all(Path dir) throws IOException {
        List<JsonObject> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.toList()) out.add(JsonParser.parseString(Files.readString(f)).getAsJsonObject());
        }
        return out;
    }

    @Test
    void raceBodyAndHumanForm() {
        assertEquals(Optional.of("tensura_anotherworld:goblin"), resolve(Optional.empty(), List.of(), "tensura:hobgoblin", false));
        assertEquals(Optional.of("tensura_anotherworld:human"), resolve(Optional.empty(), List.of(), "tensura:goblin", true));
        assertEquals(Optional.of("tensura_anotherworld:orc"), resolve(Optional.empty(), List.of(), "tensura:orc", true), "orcs have no human form");
        assertEquals(Optional.empty(), resolve(Optional.empty(), List.of(), "tensura:human", false));
    }

    @Test
    void forcedBeatsTransformationBeatsRace() {
        assertEquals(Optional.of("tensura_anotherworld:bat"), resolve(Optional.empty(), List.of("tensura:bats_mode"), "tensura:goblin", true));
        assertEquals(Optional.of("tensura_anotherworld:pig"), resolve(Optional.of("tensura_anotherworld:pig"), List.of("tensura:bats_mode"), "tensura:goblin", false));
    }

    @Test
    void shiftBeatsHumanFormButNotTransformationOrForced() {
        Optional<String> lord = Optional.of("tensura_anotherworld:demon_lord");
        assertEquals(lord, shifted(Optional.empty(), List.of(), lord, "tensura:goblin", true));
        assertEquals(lord, shifted(Optional.empty(), List.of(), lord, null, false), "a raceless body shifts too");
        assertEquals(Optional.of("tensura_anotherworld:bat"), shifted(Optional.empty(), List.of("tensura:bats_mode"), lord, "tensura:goblin", false));
        assertEquals(Optional.of("tensura_anotherworld:pig"), shifted(Optional.of("tensura_anotherworld:pig"), List.of(), lord, "tensura:goblin", false));
    }
}
