package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Every player's subordinates as last seen, so the Subordinates tab can list those that are away (unloaded) too, and a
 * preset broadcast reaches them when they're next about ({@code pending}). Stored with the overworld.
 */
public final class Roster extends SavedData {
    /**
     * One subordinate: its master, what it is, where it was, its EP and active preset; a preset order waiting for it
     * (the master's preset number, -1: none, and its name).
     */
    public record Entry(UUID owner, String name, String type, String race, String dimension, BlockPos pos, double ep, int preset,
                        int pending, String pendingName) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Entry::owner),
                Codec.STRING.fieldOf("name").forGetter(Entry::name),
                Codec.STRING.fieldOf("type").forGetter(Entry::type),
                Codec.STRING.optionalFieldOf("race", "").forGetter(Entry::race),
                Codec.STRING.fieldOf("dimension").forGetter(Entry::dimension),
                BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
                Codec.DOUBLE.optionalFieldOf("ep", 0.0).forGetter(Entry::ep),
                Codec.INT.optionalFieldOf("preset", 0).forGetter(Entry::preset),
                Codec.INT.optionalFieldOf("pending", -1).forGetter(Entry::pending),
                Codec.STRING.optionalFieldOf("pending_name", "").forGetter(Entry::pendingName)
        ).apply(i, Entry::new));

        Entry withPending(int p, String pName) {
            return new Entry(owner, name, type, race, dimension, pos, ep, preset, p, pName);
        }
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public static Roster of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Roster::new, Roster::load, null),
                "subordinates_roster");
    }

    static Roster load(CompoundTag tag, HolderLookup.Provider registries) {
        Roster r = new Roster();
        for (String key : tag.getAllKeys()) {
            Entry.CODEC.parse(NbtOps.INSTANCE, tag.get(key)).result().ifPresent(e -> r.entries.put(UUID.fromString(key), e));
        }
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        entries.forEach((id, e) -> Entry.CODEC.encodeStart(NbtOps.INSTANCE, e).result().ifPresent((Tag t) -> tag.put(id.toString(), t)));
        return tag;
    }

    /** Records a subordinate as it is now (keeping a waiting order); returns its entry. */
    public Entry seen(LivingEntity sub, UUID owner) {
        Entry was = entries.get(sub.getUUID());
        boolean same = was != null && was.owner().equals(owner);
        Entry now = new Entry(owner, TensuraBridge.name(sub), BuiltInRegistries.ENTITY_TYPE.getKey(sub.getType()).toString(),
                Lines.race(sub).map(ResourceLocation::toString).orElse(""), sub.level().dimension().location().toString(),
                sub.blockPosition(), TensuraBridge.ep(sub), TensuraBridge.activePreset(sub), same ? was.pending() : -1, same ? was.pendingName() : "");
        if (!now.equals(was)) {
            entries.put(sub.getUUID(), now);
            setDirty();                                             // written with the next save, however often it moved
        }
        return now;
    }

    /** The waiting order was carried out. */
    public void done(UUID sub) {
        Entry e = entries.get(sub);
        if (e != null && e.pending() >= 0) {
            entries.put(sub, e.withPending(-1, ""));
            setDirty();
        }
    }

    /** Leaves an order for one that is away: the master's preset {@code preset}, named {@code name}. */
    public void order(UUID sub, int preset, String name) {
        Entry e = entries.get(sub);
        if (e != null) {
            entries.put(sub, e.withPending(preset, name));
            setDirty();
        }
    }

    public void forget(UUID sub) {
        if (entries.remove(sub) != null) setDirty();
    }

    /** A player's subordinates (id, entry), by name. */
    public List<Map.Entry<UUID, Entry>> of(UUID owner) {
        return entries.entrySet().stream().filter(e -> e.getValue().owner().equals(owner))
                .sorted(Map.Entry.comparingByValue(Comparator.comparing(Entry::name))).toList();
    }
}
