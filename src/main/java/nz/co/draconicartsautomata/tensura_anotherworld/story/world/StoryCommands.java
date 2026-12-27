package nz.co.draconicartsautomata.tensura_anotherworld.story.world;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import nz.co.draconicartsautomata.tensura_anotherworld.story.core.Script;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** For operators and tests: /story shows where you are, /story to moves you, /story next finishes the current step. */
public final class StoryCommands {
    private StoryCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("story").requires(s -> s.hasPermission(2))
                .executes(c -> say(c.getSource(), c.getSource().getPlayerOrException()))
                .then(Commands.literal("next").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Script.Beat beat = Teller.beat(p);
                    if (beat != null) {
                        beat.goals().forEach(g -> Teller.state(p).held.add(g.any().getFirst().key()));
                        Teller.complete(p, beat);
                    }
                    return say(c.getSource(), p);
                }))
                .then(Commands.literal("to").then(Commands.argument("beat", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Story.script().beats().stream().map(Script.Beat::id), b))
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            String to = StringArgumentType.getString(c, "beat");
                            if (Story.script().beats().stream().noneMatch(b -> b.id().equals(to))) {
                                return 0;
                            }
                            Teller.forget(p);
                            StoryState s = Teller.state(p);
                            s.beat = to;
                            s.wait = 0;
                            s.held.clear();
                            s.flags.clear();
                            return say(c.getSource(), p);
                        }))));
    }

    private static int say(CommandSourceStack source, ServerPlayer p) {
        StoryState s = Teller.state(p);
        source.sendSuccess(() -> Component.literal("story: " + (s.beat.isEmpty() ? "not begun" : s.beat) + ", ready " + Teller.ready(p, Teller.beat(p)) + ", wait " + s.wait
                + ", flags " + s.flags + ", held " + s.held), false);
        return 1;
    }
}
