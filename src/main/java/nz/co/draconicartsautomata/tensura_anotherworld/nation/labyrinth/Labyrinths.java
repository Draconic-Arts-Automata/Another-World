package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Every nation's labyrinth, by its leader: how deep it goes, and who came farthest. */
final class Labyrinths extends SavedData {
    private static final int BOARD = 10;

    /** Somebody's best way through. */
    record Entry(UUID who, String name, int floor, int score) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("who").forGetter(Entry::who),
                Codec.STRING.fieldOf("name").forGetter(Entry::name),
                Codec.INT.fieldOf("floor").forGetter(Entry::floor),
                Codec.INT.fieldOf("score").forGetter(Entry::score)).apply(i, Entry::new));
    }

    static final class House {
        private static final Codec<House> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("floors").forGetter(h -> h.floors),
                Codec.INT.fieldOf("work").forGetter(h -> h.work),
                Entry.CODEC.listOf().fieldOf("board").forGetter(h -> h.board),
                Codec.BOOL.optionalFieldOf("ramiris", false).forGetter(h -> h.ramiris),
                Codec.DOUBLE.optionalFieldOf("magicules", 0.0).forGetter(h -> h.magicules)).apply(i, House::new));
        /** Floors open, and what the keeper has done for the next (0: not begun, its cost not paid). */
        int floors, work;
        /** The best ten, the best first. */
        List<Entry> board;
        /** Whether Ramiris has moved in: without her the gate is only stone. */
        boolean ramiris;
        /** How dense the magicules at the gate were when last seen. */
        double magicules;

        private House(int floors, int work, List<Entry> board, boolean ramiris, double magicules) {
            this.floors = floors;
            this.work = work;
            this.board = board;
            this.ramiris = ramiris;
            this.magicules = magicules;
        }

        /** Writes down a way through; its place on the board from 1, 0: none of the best, or not their own best. */
        int enter(Entry e) {
            if (board.stream().anyMatch(o -> o.who().equals(e.who()) && o.score() >= e.score())) return 0;
            List<Entry> now = new ArrayList<>(board.stream().filter(o -> !o.who().equals(e.who())).toList());
            now.add(e);
            now.sort(Comparator.comparingInt(Entry::score).reversed());
            board = List.copyOf(now.subList(0, Math.min(BOARD, now.size())));
            return board.indexOf(e) + 1;
        }
    }

    private static final Codec<Map<UUID, House>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, House.CODEC);
    private final Map<UUID, House> houses = new HashMap<>();
    /** Whether the gates from before Ramiris had to be asked have been looked through. */
    boolean moved;

    static Labyrinths of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Labyrinths::new, Labyrinths::load, null), "nation_labyrinths");
    }

    House of(UUID owner) {
        return houses.computeIfAbsent(owner, k -> new House(Labyrinth.FIRST_FLOORS, 0, List.of(), false, 0));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CODEC.encodeStart(NbtOps.INSTANCE, houses).ifSuccess(t -> tag.put("Houses", t));
        tag.putBoolean("Moved", moved);
        return tag;
    }

    private static Labyrinths load(CompoundTag tag, HolderLookup.Provider registries) {
        Labyrinths all = new Labyrinths();
        CODEC.parse(NbtOps.INSTANCE, tag.getCompound("Houses")).ifSuccess(all.houses::putAll);
        all.moved = tag.getBoolean("Moved");
        return all;
    }
}
