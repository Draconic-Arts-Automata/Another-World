package nz.co.draconicartsautomata.tensura_anotherworld.people.world;

import nz.co.draconicartsautomata.nations.people.core.LifeStage;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who wears what, and every layer they can wear has its painted textures. */
class OutfitsTest {
    private static final Path TEXTURES = Path.of("src/main/resources/assets/tensura_anotherworld/textures/entity/person/outfit");

    @Test
    void aRaceDressAWorkPieceAndAnEldersShawl() {
        assertEquals(List.of("human_tunic"), Outfits.dress("human", false, LifeStage.ADULT, "resident", "", false));
        assertEquals(List.of("dwarf_dress", "job_smith"), Outfits.dress("dwarf", true, LifeStage.ADULT, "smelter", "", false));
        assertEquals(List.of("elf_robe", "job_scholar"), Outfits.dress("elf", false, LifeStage.ADULT, "", "librarian", false));
        assertEquals(List.of("beast_wrap", "job_hunter", "elder_shawl"), Outfits.dress("beastfolk", true, LifeStage.ELDER, "explorer", "farmer", false));
        assertEquals(List.of("human_tunic", "job_guard"), Outfits.dress("human", false, LifeStage.ADULT, "", "", true));
    }

    @Test
    void childrenWearNoWorkAndOtherworlderChildrenTheirUniform() {
        assertEquals(List.of("elf_gown"), Outfits.dress("elf", true, LifeStage.CHILD, "farmer", "farmer", true));
        assertEquals(List.of("otherworlder_sailor"), Outfits.dress("otherworlder", true, LifeStage.TEEN, "", "", false));
        assertEquals(List.of("human_tunic", "job_farmer"), Outfits.dress("otherworlder", false, LifeStage.ADULT, "herder", "", false));
    }

    @Test
    void monsterRacesAreLeftToForms() {
        assertEquals(List.of(), Outfits.dress("goblin", false, LifeStage.ADULT, "farmer", "", false));
    }

    @Test
    void everyLayerIsPaintedWideAndSlim() {
        List<String> layers = Stream.of("human", "elf", "dwarf", "beastfolk", "otherworlder")
                .flatMap(r -> Stream.of(true, false).flatMap(f -> Stream.of(LifeStage.CHILD, LifeStage.ELDER).flatMap(s ->
                        Stream.of("farmer", "fisher", "miner", "smith", "cook", "innkeeper", "scholar", "healer", "guard")
                                .flatMap(j -> Outfits.dress(r, f, s, j, "", false).stream()))))
                .distinct().toList();
        assertEquals(20, layers.size(), layers.toString());
        for (String l : layers)
            for (String body : List.of("_wide", "_slim")) assertTrue(Files.exists(TEXTURES.resolve(l + body + ".png")), l + body);
    }
}
