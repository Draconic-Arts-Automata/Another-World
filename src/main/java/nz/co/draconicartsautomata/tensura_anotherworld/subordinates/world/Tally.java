package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import com.mojang.serialization.Codec;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Stat;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * A subordinate's growth stats ({@link Stat}), kept on it (an entity attachment, saved with it - it goes along when
 * Tensura turns an evolving creature into its next kind).
 */
public final class Tally {
    public static final Codec<Tally> CODEC = Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).xmap(Tally::new, t -> t.values);

    private final Map<String, Double> values;
    /** Where it stood at the last movement sample (not saved: the first sample after loading only sets it). */
    private @Nullable Vec3 lastPos;
    /** Its fighting state (not saved): the server tick it may use a skill again, the preset slot to try first, the last skill used. */
    long nextUse;
    int turn;
    @Nullable String lastUsed;

    public Tally() {
        this(Map.of());
    }

    private Tally(Map<String, Double> values) {
        this.values = new HashMap<>(values);
    }

    public double get(Stat stat) {
        return values.getOrDefault(stat.id(), 0.0);
    }

    public void add(Stat stat, double amount) {
        if (amount > 0 && stat.tallied()) values.merge(stat.id(), amount, Double::sum);
    }

    public void set(Stat stat, double amount) {
        if (stat.tallied()) values.put(stat.id(), Math.max(0, amount));
    }

    /** Every stat counted so far, by id (sorted). */
    public Map<String, Double> all() {
        return new TreeMap<>(values);
    }

    /** The skill it last used in a fight (testing: {@code /subordinates stats}), or null. */
    public @Nullable String lastUsed() {
        return lastUsed;
    }

    /** The distance moved since the last sample, or 0 the first time; remembers {@code now}. */
    double moved(Vec3 now) {
        double d = lastPos == null ? 0 : lastPos.distanceTo(now);
        lastPos = now;
        return d;
    }
}
