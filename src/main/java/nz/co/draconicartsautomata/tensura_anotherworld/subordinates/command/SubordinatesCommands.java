package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Stat;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.RosterView;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.SubordinatePayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.SubordinateView;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Appetite;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Growth;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Lines;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tally;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Operator / test tools (players use the subordinate's screen and the Subordinates tab):
 * {@code /subordinates stats <target>} - race line, EP and every growth stat tallied; the last skill used in a fight.
 * {@code /subordinates stat <target> <stat> <value>} - sets a stat (to test growth without the hours).
 * {@code /subordinates grow <target>} - runs the growth and Food Chain look now (the caller as master, if theirs).
 * {@code /subordinates appetite <target> [hungry]} - its appetite (hungry, last meal); {@code hungry} makes it hungry now.
 * {@code /subordinates screen <target> [action [arg [preset]]]} - runs a Skills-tab action as the caller and prints the screen's view.
 * {@code /subordinates tab [action [subordinate [preset]]]} - runs a Subordinates-tab order and prints the tab's view.
 */
public final class SubordinatesCommands {
    private SubordinatesCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("subordinates").requires(src -> src.hasPermission(2))
                .then(Commands.literal("stats").then(Commands.argument("target", EntityArgument.entity()).executes(SubordinatesCommands::stats)))
                .then(Commands.literal("stat").then(Commands.argument("target", EntityArgument.entity())
                        .then(Commands.argument("stat", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Stat.values()).filter(Stat::tallied).map(Stat::id), b))
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0)).executes(SubordinatesCommands::setStat)))))
                .then(Commands.literal("grow").then(Commands.argument("target", EntityArgument.entity()).executes(SubordinatesCommands::grow)))
                .then(Commands.literal("appetite").then(Commands.argument("target", EntityArgument.entity()).executes(ctx -> appetite(ctx, false))
                        .then(Commands.literal("hungry").executes(ctx -> appetite(ctx, true)))))
                .then(Commands.literal("screen").then(Commands.argument("target", EntityArgument.entity())
                        .executes(ctx -> screen(ctx, "refresh", "", -1))
                        .then(Commands.argument("action", StringArgumentType.word())
                                .executes(ctx -> screen(ctx, StringArgumentType.getString(ctx, "action"), "", -1))
                                .then(Commands.argument("arg", StringArgumentType.string())
                                        .executes(ctx -> screen(ctx, StringArgumentType.getString(ctx, "action"), StringArgumentType.getString(ctx, "arg"), -1))
                                        .then(Commands.argument("preset", IntegerArgumentType.integer(1, 64))
                                                .executes(ctx -> screen(ctx, StringArgumentType.getString(ctx, "action"), StringArgumentType.getString(ctx, "arg"),
                                                        IntegerArgumentType.getInteger(ctx, "preset") - 1)))))))
                .then(Commands.literal("tab")
                        .executes(ctx -> tab(ctx, "refresh", "", 0))
                        .then(Commands.argument("action", StringArgumentType.word())
                                .executes(ctx -> tab(ctx, StringArgumentType.getString(ctx, "action"), "", 0))
                                .then(Commands.argument("subordinate", StringArgumentType.string())
                                        .executes(ctx -> tab(ctx, StringArgumentType.getString(ctx, "action"), StringArgumentType.getString(ctx, "subordinate"), 0))
                                        .then(Commands.argument("preset", IntegerArgumentType.integer(1, 64))
                                                .executes(ctx -> tab(ctx, StringArgumentType.getString(ctx, "action"), StringArgumentType.getString(ctx, "subordinate"),
                                                        IntegerArgumentType.getInteger(ctx, "preset") - 1)))))));
    }

    private static LivingEntity living(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Entity e = EntityArgument.getEntity(ctx, "target");
        if (e instanceof LivingEntity living) return living;
        throw EntityArgument.NO_ENTITIES_FOUND.create();
    }

    private static int stats(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        LivingEntity sub = living(ctx);
        UUID owner = TensuraBridge.owner(sub);
        Tally t = sub.getData(Subordinates.TALLY);
        String line = TensuraBridge.name(sub) + ": owner " + (owner == null ? "none" : owner) + " | line " + Lines.line(sub)
                + " | race " + Lines.race(sub).map(ResourceLocation::toString).orElse("none") + " | ep " + Math.round(TensuraBridge.ep(sub))
                + " | preset " + (TensuraBridge.activePreset(sub) + 1) + " | stats " + t.all() + " | last used " + t.lastUsed();
        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        return owner == null ? 0 : 1;
    }

    private static int setStat(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        LivingEntity sub = living(ctx);
        String id = StringArgumentType.getString(ctx, "stat");
        Stat stat = Stat.byId(id).filter(Stat::tallied).orElse(null);
        if (stat == null) {
            ctx.getSource().sendFailure(Component.literal("No stat " + id));
            return 0;
        }
        double value = DoubleArgumentType.getDouble(ctx, "value");
        sub.getData(Subordinates.TALLY).set(stat, value);
        ctx.getSource().sendSuccess(() -> Component.literal(TensuraBridge.name(sub) + ": " + id + " = " + value), false);
        return 1;
    }

    private static int grow(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        LivingEntity sub = living(ctx);
        UUID owner = TensuraBridge.owner(sub);
        if (owner == null) {
            ctx.getSource().sendFailure(Component.literal(TensuraBridge.name(sub) + " is nobody's subordinate"));
            return 0;
        }
        // the caller as master if it's theirs (a test's fake player is in no player list), else the master if online
        ServerPlayer master = ctx.getSource().getPlayer() != null && owner.equals(ctx.getSource().getPlayer().getUUID())
                ? ctx.getSource().getPlayer() : ctx.getSource().getServer().getPlayerList().getPlayer(owner);
        List<Growth.Gain> gains = Growth.check(sub, master);
        String line = TensuraBridge.name(sub) + ": learned " + gains.stream().map(g -> g.skill() + " (" + g.how() + ")").toList();
        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        return gains.size();
    }

    private static int appetite(CommandContext<CommandSourceStack> ctx, boolean makeHungry) throws CommandSyntaxException {
        LivingEntity sub = living(ctx);
        long now = sub.level().getGameTime();
        if (makeHungry) Appetite.makeHungry(sub, now);
        Appetite.State s = Appetite.state(sub);
        String line = TensuraBridge.name(sub) + ": hungry " + Appetite.hungry(sub, now) + " | last meal "
                + (s.seen() ? (now - s.lastMeal()) + " ticks ago" : "not yet") + " | last food " + (s.food().isEmpty() ? "none" : s.food());
        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static int screen(CommandContext<CommandSourceStack> ctx, String action, String arg, int preset) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        LivingEntity sub = living(ctx);
        SubordinateView view = SubordinatePayloads.act(player, sub, new SubordinatePayloads.Act(sub.getUUID().toString(), action, arg, preset));
        print(ctx, player, SubordinateView.CODEC, view);
        return view.message().map(m -> m.ok() ? 1 : 0).orElse(1);
    }

    private static int tab(CommandContext<CommandSourceStack> ctx, String action, String sub, int preset) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        RosterView view = SubordinatePayloads.order(player, new SubordinatePayloads.Order(action, sub, preset));
        print(ctx, player, RosterView.CODEC, view);
        return view.message().map(m -> m.ok() ? 1 : 0).orElse(1);
    }

    private static <T> void print(CommandContext<CommandSourceStack> ctx, ServerPlayer player, Codec<T> codec, T view) {
        String json = codec.encodeStart(player.registryAccess().createSerializationContext(JsonOps.INSTANCE), view)
                .result().map(Object::toString).orElse("{}");
        ctx.getSource().sendSuccess(() -> Component.literal(json), false);
    }
}
