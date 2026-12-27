package nz.co.draconicartsautomata.tensura_anotherworld.skills.core;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MineralTest {
    private static final Path DATA = Path.of("src/main/resources/data/tensura_anotherworld/skills/mineral");

    private static Mineral parse(String json) {
        return Mineral.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void makesTheFirstOreThatExists() {
        Mineral tin = parse("""
                {"cost": 1, "ores": [{"stone": "a:tin_ore", "deepslate": "a:deep_tin_ore"}, {"stone": "b:tin_ore"}]}""");
        assertEquals("a:tin_ore", tin.made(id -> true).orElseThrow().in(false).toString());
        assertEquals("a:deep_tin_ore", tin.made(id -> true).orElseThrow().in(true).toString());
        assertEquals("b:tin_ore", tin.made(id -> id.getNamespace().equals("b")).orElseThrow().in(true).toString(), "no deepslate kind: the same ore");
        assertTrue(tin.made(id -> false).isEmpty(), "a missing mod's mineral is left out");
        assertTrue(tin.is(ResourceLocation.parse("b:tin_ore")), "either mod's ore chooses it");
        assertFalse(tin.is(ResourceLocation.parse("b:lead_ore")));
    }

    @Test
    void ourMineralsReadAndHoldNoMagicOre() throws IOException {
        List<Path> files;
        try (Stream<Path> s = Files.list(DATA)) {
            files = s.toList();
        }
        assertTrue(files.size() >= 28);
        for (Path f : files) {
            Mineral m = parse(Files.readString(f));
            assertFalse(m.ores().isEmpty(), f.toString());
            // magic ore only comes from raw iron blocks in saturated land (magicules' lore)
            for (Mineral.Ore o : m.ores()) assertFalse(o.stone().getPath().contains("mag"), f.toString());
        }
        assertEquals(files.size(), files.stream().map(f -> {
            try {
                return parse(Files.readString(f)).order();
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }).distinct().count(), "each has its own place in the list");
    }
}
