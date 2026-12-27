package nz.co.draconicartsautomata.tensura_anotherworld.nation;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.nbt.NbtOps;
import nz.co.draconicartsautomata.nations.contest.core.ContestRules;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.arena.core.StandInRule;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core.Stretch;
import nz.co.draconicartsautomata.nations.core.BuildingDef;
import nz.co.draconicartsautomata.nations.core.EventDef;
import nz.co.draconicartsautomata.nations.core.GuestKind;
import nz.co.draconicartsautomata.nations.core.Place;
import nz.co.draconicartsautomata.nations.core.ResearchDef;
import nz.co.draconicartsautomata.nations.core.RevivalDef;
import nz.co.draconicartsautomata.nations.core.RivalRace;
import nz.co.draconicartsautomata.nations.core.RoadTier;
import nz.co.draconicartsautomata.nations.core.Style;
import nz.co.draconicartsautomata.nations.core.VisitorDef;
import nz.co.draconicartsautomata.nations.core.WallTier;
import nz.co.draconicartsautomata.nations.match.core.ArenaDef;
import nz.co.draconicartsautomata.nations.match.core.Champion;
import nz.co.draconicartsautomata.nations.match.core.Cup;
import nz.co.draconicartsautomata.nations.people.data.PeopleCodecs;
import nz.co.draconicartsautomata.tensura_anotherworld.people.core.OtherworlderGift;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SlimePack's nation and people data (buildings, tiers, styles, guests, rival peoples, people races) parses with the nations framework's codecs. */
class NationDataTest {
    @Test
    void shippedDataParses() throws IOException {
        Path data = Path.of("src/main/resources/data/tensura_anotherworld/nation");
        check(data.resolve("building"), BuildingDef.CODEC);
        check(data.resolve("road_tier"), RoadTier.CODEC);
        check(data.resolve("wall_tier"), WallTier.CODEC);
        check(data.resolve("style"), Style.CODEC);
        check(data.resolve("guest"), GuestKind.CODEC);
        check(data.resolve("rival_race"), RivalRace.CODEC);
        check(data.resolve("visitor"), VisitorDef.CODEC);
        check(data.resolve("event"), EventDef.CODEC);
        check(data.resolve("arena"), ArenaDef.CODEC);
        check(data.resolve("stand_in"), StandInRule.CODEC);
        check(data.resolve("revival"), RevivalDef.CODEC);
        check(data.resolve("research"), ResearchDef.CODEC);
        check(data.resolve("place"), Place.CODEC);
        check(Path.of("src/main/resources/data/tensura_anotherworld/people/race"), PeopleCodecs.RACE);
        check(Path.of("src/main/resources/data/tensura_anotherworld/people/otherworlder_gift"), OtherworlderGift.CODEC);
    }

    @Test
    void everyBuildingHasAName() throws IOException {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/tensura_anotherworld/lang/en_us.json"))).getAsJsonObject();
        try (Stream<Path> s = Files.list(Path.of("src/main/resources/data/tensura_anotherworld/nation/building"))) {
            for (Path f : s.toList()) {
                String key = "building.tensura_anotherworld." + f.getFileName().toString().replace(".json", "");
                assertTrue(lang.has(key), key + " is in the language file");
            }
        }
    }

    @Test
    void everySubjectHasAName() throws IOException {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/tensura_anotherworld/lang/en_us.json"))).getAsJsonObject();
        try (Stream<Path> s = Files.list(Path.of("src/main/resources/data/tensura_anotherworld/nation/research"))) {
            for (Path f : s.toList()) {
                String key = "tensura_anotherworld.research." + f.getFileName().toString().replace(".json", "");
                assertTrue(lang.has(key), key + " is in the language file");
            }
        }
    }

    @Test
    void everyEventHasANameAndItsStallsAreVisitors() throws IOException {
        Path data = Path.of("src/main/resources/data/tensura_anotherworld/nation");
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/tensura_anotherworld/lang/en_us.json"))).getAsJsonObject();
        try (Stream<Path> s = Files.list(data.resolve("event"))) {
            for (Path f : s.toList()) {
                String key = "tensura_anotherworld.event." + f.getFileName().toString().replace(".json", "");
                assertTrue(lang.has(key), key + " is in the language file");
                EventDef e = EventDef.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(f))).getOrThrow();
                for (String stall : e.stalls()) {
                    assertTrue(Files.exists(data.resolve("visitor/" + stall.substring(stall.indexOf(':') + 1) + ".json")), stall + " is a visitor");
                }
            }
        }
    }

    /** The arena and the tournament: names for all of it, champions of races there are, teams their rules allow, a ring big enough. */
    @Test
    void theArenaHoldsWhatItAsksFor() throws IOException {
        Path data = Path.of("src/main/resources/data/tensura_anotherworld");
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/tensura_anotherworld/lang/en_us.json"))).getAsJsonObject();
        ArenaDef a = ArenaDef.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(data.resolve("nation/arena/ring.json")))).getOrThrow();
        assertTrue(lang.has("tensura_anotherworld.arena.ring"));
        a.lines().forEach(l -> assertTrue(lang.has("tensura_anotherworld.arena.ring.line." + l.id()), l.id()));
        for (int i = 0; i < a.ladder().tiers().size(); i++) {
            String id = a.ladder().tiers().get(i).id();
            assertTrue(lang.has("tensura_anotherworld.arena.ring.tier." + id), id);
            assertTrue(i == 0 || Files.exists(data.resolve("advancement/arena/" + id + ".json")), id);
        }
        EventDef e = EventDef.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(data.resolve("nation/event/great_tournament.json")))).getOrThrow();
        Cup cup = Cup.CODEC.parse(NbtOps.INSTANCE, e.settings()).getOrThrow();
        assertTrue(cup.rules().fits(e.signUp().orElseThrow().team().max()));
        for (Champion c : cup.champions()) assertTrue(Files.exists(data.resolve("people/race/" + c.race().substring(c.race().indexOf(':') + 1) + ".json")), c.race());
        BuildingDef b = BuildingDef.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(data.resolve("nation/building/arena.json")))).getOrThrow();
        assertTrue(b.provides().containsKey(a.venue()) && b.provides().containsKey(e.venue()));
        assertTrue(b.width() >= 12 && b.depth() >= 12);
    }

    /** The labyrinth's floors follow on each other without a gap, each has its chests' loot, and every guardian its advancement. */
    @Test
    void theLabyrinthGoesAllTheWayDown() throws IOException {
        Path data = Path.of("src/main/resources/data/tensura_anotherworld");
        List<Stretch> all = new ArrayList<>();
        try (Stream<Path> s = Files.list(data.resolve("labyrinth"))) {
            for (Path f : s.toList()) all.add(Stretch.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(f))).getOrThrow());
        }
        all.sort(Comparator.comparingInt(Stretch::from));
        int floor = 0;
        for (Stretch s : all) {
            assertEquals(floor + 1, s.from());
            floor = s.to();
            assertTrue(Files.exists(data.resolve("loot_table/" + s.loot().substring(s.loot().indexOf(':') + 1) + ".json")), s.loot());
            assertTrue(s.from() == 1 || !s.deepen().isEmpty());
            assertTrue(!s.prize().isEmpty() && !s.fee().isEmpty());
        }
        assertTrue(floor <= 63);
        for (int f = 5; f <= floor; f += 5) assertTrue(Files.exists(data.resolve("advancement/labyrinth/floor_" + f + ".json")));
    }

    /** Every craft contest reads, its themes have names, our own tags are there, and there is time enough for it. */
    @Test
    void theCraftContestsAreComplete() throws IOException {
        Path data = Path.of("src/main/resources/data/tensura_anotherworld");
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/tensura_anotherworld/lang/en_us.json"))).getAsJsonObject();
        for (String name : List.of("cooks_contest", "smiths_contest", "refiners_contest")) {
            EventDef e = EventDef.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(data.resolve("nation/event/" + name + ".json")))).getOrThrow();
            ContestRules r = ContestRules.CODEC.parse(NbtOps.INSTANCE, e.settings()).getOrThrow();
            assertTrue((e.hours().max() - e.hours().min()) * 50 >= r.seconds(), name);
            for (ContestRules.Theme t : r.themes()) {
                assertTrue(lang.has("tensura_anotherworld.contest." + t.id().substring(t.id().indexOf(':') + 1)), t.id());
                assertTrue(t.pieces().size() >= r.best(), t.id());
                for (ContestRules.Piece p : t.pieces()) {
                    p.tag().filter(x -> x.startsWith("tensura_anotherworld:")).ifPresent(x -> assertTrue(Files.exists(data.resolve("tags/item/" + x.substring(x.indexOf(':') + 1) + ".json")), x));
                }
            }
            for (String stall : e.stalls()) assertTrue(Files.exists(data.resolve("nation/visitor/" + stall.substring(stall.indexOf(':') + 1) + ".json")), stall);
        }
    }

    /** A rival people of our own builds in the style named after its entity, and both have names. */
    @Test
    void ourRivalPeoplesHaveAStyleAndAName() throws IOException {
        Path data = Path.of("src/main/resources/data/tensura_anotherworld/nation");
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/tensura_anotherworld/lang/en_us.json"))).getAsJsonObject();
        try (Stream<Path> s = Stream.concat(Files.list(data.resolve("rival_race")), Files.list(data.resolve("style")))) {
            for (Path f : s.toList()) {
                var race = JsonParser.parseString(Files.readString(f)).getAsJsonObject().get("race");
                if (race == null) {
                    String key = "tensura_anotherworld.style." + f.getFileName().toString().replace(".json", "");
                    assertTrue(lang.has(key), key + " is in the language file");
                } else if (race.getAsString().startsWith("tensura_anotherworld:")) {
                    String entity = race.getAsString().substring("tensura_anotherworld:".length());
                    assertTrue(lang.has("entity.tensura_anotherworld." + entity), entity + " has a name");
                    assertTrue(Files.exists(data.resolve("style/" + entity + ".json")), entity + " has a style");
                }
            }
        }
    }

    private static <T> void check(Path dir, Codec<T> codec) throws IOException {
        List<Path> files;
        try (Stream<Path> s = Files.list(dir)) {
            files = s.filter(p -> p.toString().endsWith(".json")).toList();
        }
        assertTrue(!files.isEmpty(), dir + " has files");
        for (Path f : files) {
            var result = codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(f)));
            assertTrue(result.isSuccess(), f + ": " + result.error().map(e -> e.message()).orElse(""));
        }
    }
}
