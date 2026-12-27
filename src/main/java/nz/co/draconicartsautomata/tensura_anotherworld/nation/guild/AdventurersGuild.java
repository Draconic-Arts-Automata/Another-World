package nz.co.draconicartsautomata.tensura_anotherworld.nation.guild;

import nz.co.draconicartsautomata.esicore.cultivation.hall.TaskBoards;
import nz.co.draconicartsautomata.esicore.cultivation.hall.Tasks;
import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.nations.Nations;
import nz.co.draconicartsautomata.nations.api.CitizenExpeditionEvent;
import nz.co.draconicartsautomata.nations.api.JobWork;
import nz.co.draconicartsautomata.nations.core.Job;
import nz.co.draconicartsautomata.nations.core.Skills;
import nz.co.draconicartsautomata.nations.world.Jobs;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.nations.world.NationStorage;
import nz.co.draconicartsautomata.nations.world.Visitors;
import nz.co.draconicartsautomata.tensura_anotherworld.TensuraAnotherWorld;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.NationExtrasConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.core.GuildRank;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.core.GuildTask;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The adventurers' guild: a nation with a Guild Hall posts tasks on its board each morning ({@link GuildBoard}), done for
 * coins, the nation's renown and a rank from F to A. The hall's workers, and the nation's adventurers who come home from
 * their expeditions, take some of them and bring the pay to the stores.
 */
public final class AdventurersGuild {
    /** What a guild may ask ({@code data/<ns>/guild/task}). */
    public static final DataRegistry<GuildTask> TASKS = new DataRegistry<>(TensuraAnotherWorld.MOD_ID, "guild/task", "guild task", GuildTask.CODEC);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, TensuraAnotherWorld.MOD_ID);
    static final Supplier<AttachmentType<Card>> CARD = ATTACHMENTS.register("guild_card",
            () -> AttachmentType.builder(() -> Card.NEW).serialize(Card.CODEC).copyOnDeath().build());
    /** Work actions a citizen's errand takes: at rank F, and more for each rank above. */
    private static final int ERRAND = 40, ERRAND_RANK = 15;

    private AdventurersGuild() {
    }

    public static void register(IEventBus modBus, IEventBus bus) {
        ATTACHMENTS.register(modBus);
        TASKS.listen();
        Nations.job(new Job(TensuraAnotherWorld.MOD_ID + ":adventurer", Skills.Kind.STRENGTH, Skills.Kind.AGILITY, 175, false, "sword"),
                Jobs.inBuilding(AdventurersGuild::work, null));
        TaskBoards.provide((level, player, pos) -> Optional.of(Guilds.at(level, pos).<nz.co.draconicartsautomata.esicore.cultivation.hall.TaskBoard>map(n -> new GuildBoard(level, n, pos)).orElse(GuildBoard.NONE)));
        bus.addListener(AdventurersGuild::onDeath);
        bus.addListener(AdventurersGuild::onExpedition);
        Trips.register(bus);
    }

    static MutableComponent say(String key, Object... args) {
        return Component.translatable("message.tensura_anotherworld.guild." + key, args);
    }

    static Card card(ServerPlayer player) {
        return player.getData(CARD);
    }

    static GuildRank rank(int done) {
        return GuildRank.of(done, NationExtrasConfig.GUILD_RANKS.get());
    }

    /** What a task is called on the board: what is slain or brought, or what waits out there. */
    static Component name(GuildTask t) {
        if (t.escort()) return say("name.escort");
        if (!t.clear()) return Tasks.targetName(t.task());
        return say("name.clear", BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(t.task().target()))
                .map(e -> e.getDescription()).orElseGet(() -> Component.literal(t.task().target())));
    }

    // ---- paying ------------------------------------------------------------------------------------------------------

    /** What the nation has of a task done, whoever did it, of {@code rank}. */
    static void reward(ServerLevel level, NationRecord nation, Guilds.Guild guild, GuildTask t, GuildRank rank) {
        Visitors.renown(level, nation, t.renown());
        guild.best = guild.best.or(rank);
        Guilds.of(level.getServer()).setDirty();
    }

    /** A posting that is done or lost is taken down. */
    static void gone(MinecraftServer server, String key) {
        Guilds guilds = Guilds.of(server);
        guilds.posting(key).ifPresent(p -> {
            p.gone = true;
            guilds.setDirty();
        });
    }

    static void milestones(ServerPlayer player, GuildRank was, GuildRank now) {
        Milestones.award(player, "guild/task");
        if (now != was) Milestones.award(player, "guild/rank_" + now.name().toLowerCase(Locale.ROOT));
    }

    // ---- hunts -------------------------------------------------------------------------------------------------------

    /** A kill counts for whoever took a task for it: their own, or one of their subordinates'. */
    private static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || Trips.fell(level, dead)) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity killer) || killer == dead) return;
        UUID owner = Tracking.owner(killer);
        ServerPlayer player = killer instanceof ServerPlayer p ? p : owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        if (player == null) return;
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString();
        for (Card.Held h : card(player).tasks()) {
            GuildTask t = TASKS.get(h.task()).orElse(null);
            if (t == null || !t.task().kill() || !t.task().target().equals(type) || h.progress() >= t.task().count()) continue;
            progress(player, h, t);
            return;
        }
    }

    /** One more of what a player's task asks for. */
    static void progress(ServerPlayer player, Card.Held h, GuildTask t) {
        player.setData(CARD, card(player).change(h.key(), x -> x.further(1)));
        int now = h.progress() + 1;
        player.displayClientMessage(now >= t.task().count() ? say("done", name(t)) : say("progress", name(t), now, t.task().count()), true);
    }

    // ---- the nation's own adventurers --------------------------------------------------------------------------------

    /** A posting for one of the nation's own, whose rank allows it: not more than they may take in a day, a delivery only from what is in store. */
    private static Optional<Guilds.Posting> errand(ServerLevel level, NationRecord nation, Guilds.Guild g, GuildRank rank) {
        if (g.postings.stream().filter(p -> p.citizen).count() >= NationExtrasConfig.GUILD_BY_CITIZENS.get()) return Optional.empty();
        for (Guilds.Posting p : g.postings) {
            GuildTask t = TASKS.get(p.task).orElse(null);
            if (t == null || p.taker != null || p.gone || t.rank().compareTo(rank) > 0) continue;
            if (t.task().kind().equals("deliver")) {
                Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(t.task().target())).orElse(null);
                if (item == null || NationStorage.countLocal(level, nation, item) < 2L * t.task().count()) continue;
                if (NationStorage.take(level, nation, item, t.task().count()) < t.task().count()) continue;
            }
            return Optional.of(p);
        }
        return Optional.empty();
    }

    private static void take(Guilds.Posting p, NationRecord.Citizen c) {
        p.taker = c.id;
        p.takerName = c.name;
        p.citizen = true;
    }

    /** One action of the hall's worker: their errand goes on, or they take a new one. */
    private static boolean work(JobWork.Context ctx) {
        Guilds guilds = Guilds.of(ctx.level().getServer());
        Guilds.Guild g = guilds.of(ctx.level(), ctx.nation());
        NationRecord.Citizen c = ctx.citizen();
        Guilds.Errand on = g.out.get(c.id);
        GuildTask t = on == null ? null : TASKS.get(on.task()).orElse(null);
        if (t == null) {
            g.out.remove(c.id);
            Guilds.Posting p = errand(ctx.level(), ctx.nation(), g, rank(g.done.getOrDefault(c.id, 0))).orElse(null);
            if (p == null) return false;
            take(p, c);
            g.out.put(c.id, new Guilds.Errand(p.task, 0));
        } else if (on.progress() + 1 < ERRAND + ERRAND_RANK * t.rank().ordinal()) {
            g.out.put(c.id, new Guilds.Errand(on.task(), on.progress() + 1));
        } else {
            g.out.remove(c.id);
            finish(ctx.level(), ctx.nation(), g, c, t);
        }
        guilds.setDirty();
        return true;
    }

    private static void finish(ServerLevel level, NationRecord nation, Guilds.Guild g, NationRecord.Citizen c, GuildTask t) {
        int done = g.done.merge(c.id, 1, Integer::sum);
        NationStorage.deliver(level, nation, List.of(t.task().reward().toStack()), nation.core);
        GuildRank rank = rank(done);
        reward(level, nation, g, t, rank);
        ServerPlayer leader = level.getServer().getPlayerList().getPlayer(nation.owner);
        if (leader != null && rank != rank(done - 1)) leader.sendSystemMessage(say("citizen_rank", c.name, rank.name()));
    }

    /** An explorer or adventurer who comes home did a task of the board on the way. */
    private static void onExpedition(CitizenExpeditionEvent event) {
        if (!(event.explorer().level() instanceof ServerLevel level)) return;
        for (NationRecord nation : NationData.get(level.getServer()).all()) {
            NationRecord.Citizen c = nation.citizens.get(event.explorer().getUUID());
            if (c == null) continue;
            if (!Guilds.has(nation)) return;
            Guilds guilds = Guilds.of(level.getServer());
            Guilds.Guild g = guilds.of(level, nation);
            errand(level, nation, g, rank(g.done.getOrDefault(c.id, 0))).ifPresent(p -> {
                take(p, c);
                p.gone = true;
                TASKS.get(p.task).ifPresent(t -> finish(level, nation, g, c, t));
            });
            return;
        }
    }
}
