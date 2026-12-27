package nz.co.draconicartsautomata.tensura_anotherworld.summons.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.core.Wish;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.Calls;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.Gifted;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.Kin;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.NightCallers;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.Service;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** For operators and tests; players need none of these. */
public final class SummonsCommands {
    private SummonsCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("summons").requires(s -> s.hasPermission(2))
            .then(Commands.literal("call").then(Commands.argument("player", EntityArgument.player())
                .executes(c -> call(c, null))
                .then(Commands.argument("wish", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Wish.values()).map(Wish::id), b))
                    .executes(c -> call(c, wish(StringArgumentType.getString(c, "wish")))))))
            .then(Commands.literal("answer").then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("answer", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Service.Answer.values()).map(a -> a.name().toLowerCase(Locale.ROOT)), b))
                    .executes(c -> {
                        String said = StringArgumentType.getString(c, "answer");
                        for (Service.Answer a : Service.Answer.values()) {
                            if (a.name().equalsIgnoreCase(said)) {
                                Calls.answer(EntityArgument.getPlayer(c, "player"), a);
                                return say(c, "answered " + said);
                            }
                        }
                        return 0;
                    }))))
            .then(Commands.literal("night").then(Commands.argument("player", EntityArgument.player())
                .executes(c -> NightCallers.begin(EntityArgument.getPlayer(c, "player")) ? say(c, "a night caller begins") : say(c, "no open ground") - 1)))
            .then(Commands.literal("gift").then(Commands.argument("who", EntityArgument.entity()).executes(c ->
                EntityArgument.getEntity(c, "who") instanceof Mob mob
                    ? say(c, Gifted.gift(mob).map(k -> k.id() + (Gifted.master(mob) ? " master" : "")).orElse("none")) : 0)))
            .then(Commands.literal("cast").then(Commands.argument("who", EntityArgument.entity())
                .then(Commands.argument("kin", StringArgumentType.word()).then(Commands.argument("rank", IntegerArgumentType.integer(0, 2))
                    .executes(c -> EntityArgument.getEntity(c, "who") instanceof Mob mob && Gifted.summon(c.getSource().getLevel(), mob,
                        Kin.byId(StringArgumentType.getString(c, "kin")), IntegerArgumentType.getInteger(c, "rank"), mob.getTarget())
                        ? say(c, "casting") : 0))))));
    }

    private static Wish wish(String id) {
        return Arrays.stream(Wish.values()).filter(w -> w.id().equals(id)).findFirst().orElse(null);
    }

    private static int call(CommandContext<CommandSourceStack> c, Wish wish) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(c, "player");
        Optional<Kin> kin = Calls.callable(player);
        if (kin.isEmpty()) {
            return say(c, "nobody can call them where and as they are") - 1;
        }
        if (!Calls.find(player, kin.get())) {
            return say(c, "no village or labyrinth to call from in this world") - 1;
        }
        return Calls.offer(player, kin.get(), wish) ? say(c, "a call for " + kin.get().id()) : say(c, "no room, or already called") - 1;
    }

    private static int say(CommandContext<CommandSourceStack> c, String what) {
        c.getSource().sendSuccess(() -> Component.literal(what), false);
        return 1;
    }
}
