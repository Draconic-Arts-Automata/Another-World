package nz.co.draconicartsautomata.tensura_anotherworld.nation.guild;

import nz.co.draconicartsautomata.nations.core.BuildingDef;
import nz.co.draconicartsautomata.nations.world.Construction;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.NationExtrasConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.core.GuildRank;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.core.GuildTask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/** The guild of every nation that has a Guild Hall: what is posted today, and what its own adventurers have done. */
final class Guilds extends SavedData {
    /** What a building of a guild provides. */
    static final String PROVIDES = "guild";

    /** One posting of the day; {@code taker}: whoever took it, by id and name. */
    static final class Posting {
        final String key;
        final ResourceLocation task;
        @Nullable UUID taker;
        String takerName = "";
        /** Taken by one of the nation's own people; done or lost: no longer up. */
        boolean citizen, gone;

        private Posting(String key, ResourceLocation task) {
            this.key = key;
            this.task = task;
        }
    }

    /** What a citizen is out on. */
    record Errand(ResourceLocation task, int progress) {
    }

    static final class Guild {
        private long day = -1;
        final List<Posting> postings = new ArrayList<>();
        final Map<UUID, Integer> done = new HashMap<>();
        final Map<UUID, Errand> out = new HashMap<>();
        /** The highest rank anybody has handed in a task here at: what the board asks for grows with it. */
        GuildRank best = GuildRank.F;

        Optional<Posting> posting(String key) {
            return postings.stream().filter(p -> p.key.equals(key)).findFirst();
        }
    }

    private final Map<UUID, Guild> guilds = new HashMap<>();

    static Guilds of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Guilds::new, Guilds::load, null), "adventurers_guilds");
    }

    /** The nation whose guild a board at {@code pos} belongs to: the one whose land it stands on, if it has a hall. */
    static Optional<NationRecord> at(ServerLevel level, BlockPos pos) {
        return NationData.get(level.getServer()).all().stream().filter(n -> n.dimension == level.dimension() && n.inTerritory(pos) && has(n)).findFirst();
    }

    static boolean has(NationRecord nation) {
        for (NationRecord.Built b : nation.built) {
            BuildingDef def = Construction.def(b.building());
            if (def != null && def.provides().getOrDefault(PROVIDES, 0) > 0) return true;
        }
        return false;
    }

    /** A nation's guild, its board new each morning. */
    Guild of(ServerLevel level, NationRecord nation) {
        Guild g = guilds.computeIfAbsent(nation.owner, k -> new Guild());
        long day = level.getDayTime() / 24_000;
        if (g.day == day) return g;
        g.day = day;
        g.postings.clear();
        Map<String, GuildTask> all = new HashMap<>();
        boolean outside = !level.dimensionType().hasCeiling();                  // there is no going out under a roof
        AdventurersGuild.TASKS.all().forEach((id, t) -> {
            if (outside || !t.trip()) all.put(id.toString(), t);
        });
        for (String id : GuildTask.roll(all, NationExtrasConfig.GUILD_POSTINGS.get(), g.best, new Random(level.random.nextLong())))
            g.postings.add(new Posting(UUID.randomUUID().toString(), ResourceLocation.parse(id)));
        setDirty();
        return g;
    }

    /** The posting with this key, whichever board it hangs at (none once its day is over). */
    Optional<Posting> posting(String key) {
        return guilds.values().stream().flatMap(g -> g.posting(key).stream()).findFirst();
    }

    // ---- saving ------------------------------------------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        guilds.forEach((owner, g) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Owner", owner);
            t.putLong("Day", g.day);
            t.putString("Best", g.best.name());
            ListTag postings = new ListTag();
            for (Posting p : g.postings) {
                CompoundTag pt = new CompoundTag();
                pt.putString("Key", p.key);
                pt.putString("Task", p.task.toString());
                if (p.taker != null) pt.putUUID("Taker", p.taker);
                pt.putString("Name", p.takerName);
                pt.putBoolean("Citizen", p.citizen);
                pt.putBoolean("Gone", p.gone);
                postings.add(pt);
            }
            t.put("Postings", postings);
            ListTag people = new ListTag();
            for (UUID who : g.done.keySet()) {
                CompoundTag ct = new CompoundTag();
                ct.putUUID("Who", who);
                ct.putInt("Done", g.done.get(who));
                people.add(ct);
            }
            t.put("Done", people);
            ListTag out = new ListTag();
            g.out.forEach((who, e) -> {
                CompoundTag et = new CompoundTag();
                et.putUUID("Who", who);
                et.putString("Task", e.task().toString());
                et.putInt("Progress", e.progress());
                out.add(et);
            });
            t.put("Out", out);
            list.add(t);
        });
        tag.put("Guilds", list);
        return tag;
    }

    private static Guilds load(CompoundTag tag, HolderLookup.Provider registries) {
        Guilds all = new Guilds();
        for (Tag gt : tag.getList("Guilds", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) gt;
            Guild g = new Guild();
            g.day = t.getLong("Day");
            g.best = GuildRank.valueOf(t.getString("Best"));
            for (Tag x : t.getList("Postings", Tag.TAG_COMPOUND)) {
                CompoundTag pt = (CompoundTag) x;
                Posting p = new Posting(pt.getString("Key"), ResourceLocation.parse(pt.getString("Task")));
                if (pt.hasUUID("Taker")) p.taker = pt.getUUID("Taker");
                p.takerName = pt.getString("Name");
                p.citizen = pt.getBoolean("Citizen");
                p.gone = pt.getBoolean("Gone");
                g.postings.add(p);
            }
            for (Tag x : t.getList("Done", Tag.TAG_COMPOUND)) g.done.put(((CompoundTag) x).getUUID("Who"), ((CompoundTag) x).getInt("Done"));
            for (Tag x : t.getList("Out", Tag.TAG_COMPOUND)) {
                CompoundTag et = (CompoundTag) x;
                g.out.put(et.getUUID("Who"), new Errand(ResourceLocation.parse(et.getString("Task")), et.getInt("Progress")));
            }
            all.guilds.put(t.getUUID("Owner"), g);
        }
        return all;
    }
}
