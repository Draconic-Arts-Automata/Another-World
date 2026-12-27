package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * The elemental lords altars have called, and the True Dragons of the cradles: where each was last seen, and whether it has fallen - so an altar can tell a
 * lord that is only unloaded from one that is gone. Stored with the overworld.
 */
public final class LordRecords extends SavedData {
    public record Seen(ResourceKey<Level> dimension, BlockPos pos, boolean fallen) {
    }

    private final Map<UUID, Seen> lords = new HashMap<>();

    public static LordRecords of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(LordRecords::new, LordRecords::load, null), "elemental_lords");
    }

    /** What is known of a called lord. */
    @Nullable
    public Seen get(UUID lord) {
        return lords.get(lord);
    }

    /** A lord an altar called is here. */
    public void put(UUID lord, ResourceKey<Level> dimension, BlockPos pos) {
        set(lord, new Seen(dimension, pos.immutable(), false));
    }

    /** A called lord is where it stands now; lords no altar called aren't kept. */
    public void seen(Entity lord) {
        if (lords.containsKey(lord.getUUID())) put(lord.getUUID(), lord.level().dimension(), lord.blockPosition());
    }

    /** A called lord died or was removed. */
    public void fallen(UUID lord) {
        Seen was = lords.get(lord);
        if (was != null) set(lord, new Seen(was.dimension(), was.pos(), true));
    }

    public void forget(UUID lord) {
        if (lords.remove(lord) != null) setDirty();
    }

    private void set(UUID lord, Seen now) {
        if (!now.equals(lords.put(lord, now))) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        lords.forEach((id, s) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Lord", id);
            t.putString("Dimension", s.dimension().location().toString());
            t.putLong("Pos", s.pos().asLong());
            t.putBoolean("Fallen", s.fallen());
            list.add(t);
        });
        tag.put("Lords", list);
        return tag;
    }

    private static LordRecords load(CompoundTag tag, HolderLookup.Provider registries) {
        LordRecords out = new LordRecords();
        for (Tag t : tag.getList("Lords", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            out.lords.put(c.getUUID("Lord"), new Seen(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(c.getString("Dimension"))),
                    BlockPos.of(c.getLong("Pos")), c.getBoolean("Fallen")));
        }
        return out;
    }
}
