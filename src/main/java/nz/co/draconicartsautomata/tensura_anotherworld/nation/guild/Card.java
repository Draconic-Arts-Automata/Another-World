package nz.co.draconicartsautomata.tensura_anotherworld.nation.guild;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** What the guild knows of a player: how many tasks they have done, and those they have taken. */
record Card(int done, List<Held> tasks) {
    static final Card NEW = new Card(0, List.of());
    static final Codec<Card> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("done").forGetter(Card::done),
            Held.CODEC.listOf().fieldOf("tasks").forGetter(Card::tasks)).apply(i, Card::new));

    /** A task taken: its posting's key, which task, how far along, and the place it is done at, if it has one. */
    record Held(String key, ResourceLocation task, int progress, Optional<Trip> trip) {
        static final Codec<Held> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("key").forGetter(Held::key),
                ResourceLocation.CODEC.fieldOf("task").forGetter(Held::task),
                Codec.INT.fieldOf("progress").forGetter(Held::progress),
                Trip.CODEC.optionalFieldOf("trip").forGetter(Held::trip)).apply(i, Held::new));

        Held further(int by) {
            return new Held(key, task, progress + by, trip);
        }

        Held with(Trip now) {
            return new Held(key, task, progress, Optional.of(now));
        }
    }

    /**
     * A place out there: where it is (who is escorted moves it along), the guild's board, those who were put there, whether
     * who is escorted walks with the player yet, how far it was at first and how many ambushes were met.
     */
    record Trip(ResourceKey<Level> dimension, BlockPos place, BlockPos home, List<UUID> there, boolean walking, int far, int ambushes) {
        static final Codec<Trip> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Trip::dimension),
                BlockPos.CODEC.fieldOf("place").forGetter(Trip::place),
                BlockPos.CODEC.fieldOf("home").forGetter(Trip::home),
                UUIDUtil.CODEC.listOf().fieldOf("there").forGetter(Trip::there),
                Codec.BOOL.fieldOf("walking").forGetter(Trip::walking),
                Codec.INT.fieldOf("far").forGetter(Trip::far),
                Codec.INT.fieldOf("ambushes").forGetter(Trip::ambushes)).apply(i, Trip::new));

        Trip at(BlockPos now) {
            return new Trip(dimension, now, home, there, walking, far, ambushes);
        }

        Trip with(List<UUID> now) {
            return new Trip(dimension, place, home, List.copyOf(now), walking, far, ambushes);
        }

        Trip walks() {
            return new Trip(dimension, place, home, there, true, far, ambushes);
        }

        Trip ambushed() {
            return new Trip(dimension, place, home, there, walking, far, ambushes + 1);
        }
    }

    Optional<Held> held(String key) {
        return tasks.stream().filter(h -> h.key().equals(key)).findFirst();
    }

    Card plus(Held one) {
        List<Held> now = new ArrayList<>(tasks);
        now.add(one);
        return new Card(done, List.copyOf(now));
    }

    Card without(String key) {
        return new Card(done, tasks.stream().filter(h -> !h.key().equals(key)).toList());
    }

    Card change(String key, UnaryOperator<Held> how) {
        return new Card(done, tasks.stream().map(h -> h.key().equals(key) ? how.apply(h) : h).toList());
    }

    Card paid(String key) {
        return new Card(done + 1, without(key).tasks);
    }
}
