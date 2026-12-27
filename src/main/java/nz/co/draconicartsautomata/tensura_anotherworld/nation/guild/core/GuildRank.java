package nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.List;

/** An adventurer's rank, by how many tasks they have done. */
public enum GuildRank {
    F, E, D, C, B, A;

    public static final Codec<GuildRank> CODEC = Codec.STRING.comapFlatMap(s -> {
        for (GuildRank r : values()) if (r.name().equals(s)) return DataResult.success(r);
        return DataResult.error(() -> "no such rank: " + s + " (F, E, D, C, B, A)");
    }, GuildRank::name);

    /** The rank of someone with {@code done} tasks; {@code steps}: how many each rank after F takes. */
    public static GuildRank of(int done, List<? extends Integer> steps) {
        int rank = 0;
        while (rank < Math.min(steps.size(), values().length - 1) && done >= steps.get(rank)) rank++;
        return values()[rank];
    }

    /** Tasks still to do until the next rank; 0 at the top. */
    public static int toNext(int done, List<? extends Integer> steps) {
        int next = of(done, steps).ordinal();
        return next >= Math.min(steps.size(), values().length - 1) ? 0 : steps.get(next) - done;
    }

    public GuildRank or(GuildRank other) {
        return compareTo(other) >= 0 ? this : other;
    }
}
