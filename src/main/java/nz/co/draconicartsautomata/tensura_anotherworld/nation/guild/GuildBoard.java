package nz.co.draconicartsautomata.tensura_anotherworld.nation.guild;

import nz.co.draconicartsautomata.esicore.cultivation.hall.BoardRules;
import nz.co.draconicartsautomata.esicore.cultivation.hall.BoardView;
import nz.co.draconicartsautomata.esicore.cultivation.hall.Carried;
import nz.co.draconicartsautomata.esicore.cultivation.hall.TaskBoard;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.nations.world.Visitors;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.NationExtrasConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.core.GuildRank;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.core.GuildTask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.AdventurersGuild.card;
import static nz.co.draconicartsautomata.tensura_anotherworld.nation.guild.AdventurersGuild.say;

/** A guild's board as a player uses it: the day's postings, and the player's own tasks wherever they took them. */
record GuildBoard(ServerLevel level, NationRecord nation, BlockPos board) implements TaskBoard {
    /** A board that belongs to no guild: it says how there comes to be one. */
    static final TaskBoard NONE = new TaskBoard() {
        @Override
        public BoardView view(ServerPlayer player) {
            return new BoardView(Component.translatable("block.esicore.task_board"), List.of(), 1, false, Optional.empty(), Optional.of(say("no_guild")));
        }

        @Override
        public Component take(ServerPlayer player, String key) {
            return say("no_guild");
        }

        @Override
        public Component handIn(ServerPlayer player, String key) {
            return say("no_guild");
        }

        @Override
        public Component collect(ServerPlayer player, String key) {
            return say("no_guild");
        }
    };

    private Guilds.Guild guild() {
        return Guilds.of(level.getServer()).of(level, nation);
    }

    // ---- what it shows -----------------------------------------------------------------------------------------------

    @Override
    public BoardView view(ServerPlayer player) {
        Card card = card(player);
        GuildRank rank = AdventurersGuild.rank(card.done());
        List<BoardView.Entry> entries = new ArrayList<>();
        for (Card.Held h : card.tasks())
            AdventurersGuild.TASKS.get(h.task()).ifPresent(t -> entries.add(entry(h.key(), t, h.progress(), BoardView.State.MINE, Trips.hint(player, t, h))));
        for (Guilds.Posting p : guild().postings) {
            GuildTask t = AdventurersGuild.TASKS.get(p.task).orElse(null);
            if (t == null || p.gone || card.held(p.key).isPresent()) continue;
            if (p.taker != null) entries.add(entry(p.key, t, 0, BoardView.State.TAKEN, Optional.of(say("taken_by", p.takerName))));
            else if (t.rank().compareTo(rank) > 0) entries.add(entry(p.key, t, 0, BoardView.State.LOCKED, Optional.of(say("needs_rank", t.rank().name()))));
            else entries.add(entry(p.key, t, 0, BoardView.State.OPEN, t.trip() ? Optional.of(say("hint." + t.task().kind())) : Optional.empty()));
        }
        int more = GuildRank.toNext(card.done(), NationExtrasConfig.GUILD_RANKS.get());
        Component title = more == 0 ? say("title_top", nation.title(), rank.name()) : say("title", nation.title(), rank.name(), more);
        return new BoardView(title, entries, NationExtrasConfig.GUILD_AT_ONCE.get(), true, Optional.empty(), Optional.empty());
    }

    private static BoardView.Entry entry(String key, GuildTask t, int progress, BoardView.State state, Optional<Component> hint) {
        MutableComponent ask = say("ask." + t.task().kind(), t.task().count());
        return new BoardView.Entry(key, !t.task().kind().equals("deliver"), t.task().target(), AdventurersGuild.name(t), t.task().count(), progress, state,
                t.task().reward(), Optional.empty(), Optional.of(say("ask", t.rank().name(), ask)), hint);
    }

    // ---- what it does ------------------------------------------------------------------------------------------------

    @Override
    public Component take(ServerPlayer player, String key) {
        Card card = card(player);
        long has = card.tasks().stream().filter(h -> AdventurersGuild.TASKS.get(h.task()).isPresent()).count();   // (one no longer in the data can't be seen or dropped)
        if (has >= NationExtrasConfig.GUILD_AT_ONCE.get()) return Component.translatable("message.esicore.board.most", NationExtrasConfig.GUILD_AT_ONCE.get());
        Guilds.Posting p = guild().posting(key).filter(x -> x.taker == null && !x.gone).orElse(null);
        GuildTask t = p == null ? null : AdventurersGuild.TASKS.get(p.task).orElse(null);
        if (t == null) return Component.translatable("message.esicore.board.gone");
        if (t.rank().compareTo(AdventurersGuild.rank(card.done())) > 0) return say("needs_rank", t.rank().name());
        if (t.clear() && level.getDifficulty() == Difficulty.PEACEFUL) return say("peaceful");
        Card.Held held = new Card.Held(key, p.task, 0, t.trip() ? Optional.of(Trips.plan(level, board, t)) : Optional.empty());
        p.taker = player.getUUID();
        p.takerName = player.getGameProfile().getName();
        Guilds.of(level.getServer()).setDirty();
        player.setData(AdventurersGuild.CARD, card.plus(held));
        Trips.compass(player, t, held);
        return Component.translatable("message.esicore.board.taken");
    }

    @Override
    public Component handIn(ServerPlayer player, String key) {
        Card.Held h = card(player).held(key).orElse(null);
        GuildTask t = h == null ? null : AdventurersGuild.TASKS.get(h.task()).orElse(null);
        if (t == null || !t.task().kind().equals("deliver")) return Component.translatable("message.esicore.board.no_task");
        Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(t.task().target())).orElse(null);
        int n = item == null ? 0 : BoardRules.handIn(Carried.count(player.getInventory(), s -> s.is(item)), h.progress(), t.task().count());
        if (n == 0) return Component.translatable("message.esicore.board.nothing");
        Carried.take(player.getInventory(), s -> s.is(item), n);
        player.setData(AdventurersGuild.CARD, card(player).change(key, x -> x.further(n)));
        return h.progress() + n >= t.task().count() ? collect(player, key) : Component.translatable("message.esicore.board.handed", n);
    }

    @Override
    public Component collect(ServerPlayer player, String key) {
        Card card = card(player);
        Card.Held h = card.held(key).orElse(null);
        GuildTask t = h == null ? null : AdventurersGuild.TASKS.get(h.task()).orElse(null);
        if (t == null || h.progress() < t.task().count()) return Component.translatable("message.esicore.board.not_done");
        GuildRank was = AdventurersGuild.rank(card.done());
        Card now = card.paid(key);
        player.setData(AdventurersGuild.CARD, now);
        Trips.over(player, h);
        AdventurersGuild.gone(level.getServer(), key);
        ItemStack pay = t.task().reward().toStack();
        Component said = say("paid", pay.getCount(), pay.getHoverName());
        player.getInventory().placeItemBackInInventory(pay);
        GuildRank rank = AdventurersGuild.rank(now.done());
        AdventurersGuild.reward(level, nation, guild(), t, rank);
        AdventurersGuild.milestones(player, was, rank);
        return rank == was ? said : say("paid_rank", said, rank.name());
    }

    @Override
    public Optional<Component> drop(ServerPlayer player, String key) {
        Card card = card(player);
        Card.Held h = card.held(key).orElse(null);
        if (h == null) return Optional.empty();
        player.setData(AdventurersGuild.CARD, card.without(key));
        Trips.over(player, h);
        Guilds guilds = Guilds.of(level.getServer());
        guilds.posting(key).ifPresent(p -> {                                     // up for somebody else again
            p.taker = null;
            p.takerName = "";
            guilds.setDirty();
        });
        return Optional.of(say("dropped"));
    }
}
