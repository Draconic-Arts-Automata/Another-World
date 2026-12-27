package nz.co.draconicartsautomata.tensura_anotherworld.magicules.core;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConversionRuleTest {
    private static ConversionRule parse(String json) {
        return ConversionRule.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void readsIdsTagsAndTheOptionalNeighbour() {
        ConversionRule rule = parse("""
                {"from": "#c:ores/iron", "to": "tensura:magic_ore", "min_density": 5000, "absorbs": 6000,
                 "requires_adjacent": "tensura:magic_ore"}""");
        assertTrue(rule.from().tag());
        assertEquals("c:ores/iron", rule.from().id().toString());
        assertEquals("tensura:magic_ore", rule.requiresAdjacent().orElseThrow().toString());
    }

    @Test
    void absorbsOnlyUnderAHighLoad() {
        ConversionRule rule = parse("""
                {"from": "minecraft:raw_iron_block", "to": "tensura:magic_ore_block", "min_density": 5000, "absorbs": 6000}""");
        assertFalse(rule.absorbsAt(4_999));
        assertTrue(rule.absorbsAt(5_000));
    }

    @Test
    void aRicherLoadGivesMoreAndManyBlocksShareIt() {
        assertEquals(250, Absorption.drawn(5_000, 1, 10, 0.005, 0.05), 1e-9);
        assertEquals(1_000, Absorption.drawn(20_000, 10, 10, 0.005, 0.05), 1e-9);
        assertEquals(100, Absorption.drawn(20_000, 100, 10, 0.005, 0.05), 1e-9);
        assertEquals(0, Absorption.drawn(20_000, 0, 10, 0.005, 0.05));
    }

    @Test
    void whatABlockHoldsIsKeptAndForgottenWithTheBlock() {
        Absorption held = new Absorption();
        held.put(1, 500);
        held.put(2, 700);
        var json = Absorption.CODEC.encodeStart(JsonOps.INSTANCE, held).getOrThrow();
        Absorption read = Absorption.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(500, read.held(1));
        read.keep(List.of(2L));
        assertEquals(0, read.held(1));
        assertEquals(700, read.held(2));
    }

    @Test
    void rejectsANegativeAmount() {
        var result = ConversionRule.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"from": "minecraft:stone", "to": "tensura:magic_ore", "min_density": 1, "absorbs": -2}"""));
        assertTrue(result.error().isPresent());
    }
}
