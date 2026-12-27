package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Random;

/**
 * Some floors of every labyrinth, from {@code data/<ns>/labyrinth/*.json}: what they are built of, who lives there, and what is to be had.
 *
 * @param from     the first floor it is for; it goes on to where the next begins
 * @param to       the last floor
 * @param rooms    rooms along each side
 * @param floor    blocks of the floor, the walls, the roof, and the lamps
 * @param monsters who lives there, drawn by weight; {@code count}: how many on its first floor, one more every second floor
 * @param guardian who guards the way down on every fifth floor
 * @param chests   chests on a floor, and their loot table
 * @param prize    what each gets for passing a guardian, once a day
 * @param deepen   what the keeper takes from the stores for each floor
 * @param fee      what a visitor pays who came as far as this
 */
public record Stretch(int from, int to, int rooms, String floor, String wall, String roof, String lamp, List<Kind> monsters, int count, Kind guardian,
                      int chests, String loot, List<Amount> prize, List<Amount> deepen, List<Amount> fee) {
    /** A creature; for a guardian {@code weight} is how many there are. */
    public record Kind(String entity, int weight) {
        static final Codec<Kind> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("entity").forGetter(Kind::entity),
                Codec.intRange(1, 100).optionalFieldOf("weight", 1).forGetter(Kind::weight)).apply(i, Kind::new));
    }

    public record Amount(String item, int count) {
        public static final Codec<Amount> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("item").forGetter(Amount::item),
                Codec.intRange(1, 4096).optionalFieldOf("count", 1).forGetter(Amount::count)).apply(i, Amount::new));
    }

    private record Look(String floor, String wall, String roof, String lamp) {
        static final Codec<Look> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("floor").forGetter(Look::floor), Codec.STRING.fieldOf("wall").forGetter(Look::wall),
                Codec.STRING.fieldOf("roof").forGetter(Look::roof), Codec.STRING.fieldOf("lamp").forGetter(Look::lamp)).apply(i, Look::new));
    }

    public static final Codec<Stretch> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 1000).fieldOf("from").forGetter(Stretch::from),
            Codec.intRange(1, 1000).fieldOf("to").forGetter(Stretch::to),
            Codec.intRange(3, 10).fieldOf("rooms").forGetter(Stretch::rooms),
            Look.CODEC.fieldOf("blocks").forGetter(s -> new Look(s.floor, s.wall, s.roof, s.lamp)),
            Kind.CODEC.listOf(1, 32).fieldOf("monsters").forGetter(Stretch::monsters),
            Codec.intRange(1, 40).fieldOf("count").forGetter(Stretch::count),
            Kind.CODEC.fieldOf("guardian").forGetter(Stretch::guardian),
            Codec.intRange(0, 8).optionalFieldOf("chests", 2).forGetter(Stretch::chests),
            Codec.STRING.fieldOf("loot").forGetter(Stretch::loot),
            Amount.CODEC.listOf().optionalFieldOf("prize", List.of()).forGetter(Stretch::prize),
            Amount.CODEC.listOf().optionalFieldOf("deepen", List.of()).forGetter(Stretch::deepen),
            Amount.CODEC.listOf().optionalFieldOf("fee", List.of()).forGetter(Stretch::fee)
    ).apply(i, (from, to, rooms, look, monsters, count, guardian, chests, loot, prize, deepen, fee) ->
            new Stretch(from, to, rooms, look.floor, look.wall, look.roof, look.lamp, monsters, count, guardian, chests, loot, prize, deepen, fee)));

    /** How many monsters live on a floor when {@code party} go in together. */
    public int monsters(int number, int party) {
        return Math.min(40, count + (number - from) / 2 + 2 * Math.max(0, party - 1));
    }

    /** One of them by weight. */
    public String monster(Random random) {
        int at = random.nextInt(monsters.stream().mapToInt(Kind::weight).sum());
        for (Kind k : monsters) if ((at -= k.weight) < 0) return k.entity;
        return monsters.get(0).entity;
    }
}
