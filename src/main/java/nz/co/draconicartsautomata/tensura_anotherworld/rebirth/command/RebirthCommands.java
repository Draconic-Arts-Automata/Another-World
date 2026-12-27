package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.Rebirth;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.RebirthConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.core.Ladder;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.network.SoulPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.network.SoulView;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.world.Soul;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.world.SoulActions;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The Soul tab of the Character screen (K) is the way in for players; these commands do the same from chat.
 * {@code /rebirth} - your soul grade, what the next one needs, your locked skills.
 * {@code /rebirth lock <skill>} / {@code unlock <skill>} - choose skills to keep through the next reincarnation.
 * {@code /rebirth ascend} - reincarnate (Tensura's full reset, race chosen again) into the next grade, once its
 * requirements are met in this life. Locked skills come back; the grade's bonus stays for good.
 * Operator: {@code /rebirth screen [action] [skill]} - runs a Soul-tab action and prints the tab's view (testing).
 */
public final class RebirthCommands {
    private RebirthCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("rebirth")
                .executes(RebirthCommands::status)
                .then(Commands.literal("lock").then(Commands.argument("skill", ResourceLocationArgument.id())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(TensuraBridge.skills(ctx.getSource().getPlayerOrException()), b))
                        .executes(ctx -> reply(ctx, SoulActions.lock(ctx.getSource().getPlayerOrException(), ResourceLocationArgument.getId(ctx, "skill").toString())))))
                .then(Commands.literal("unlock").then(Commands.argument("skill", ResourceLocationArgument.id())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(ctx.getSource().getPlayerOrException().getData(Rebirth.SOUL).locked(), b))
                        .executes(ctx -> reply(ctx, SoulActions.unlock(ctx.getSource().getPlayerOrException(), ResourceLocationArgument.getId(ctx, "skill").toString())))))
                .then(Commands.literal("ascend").executes(ctx -> reply(ctx, SoulActions.ascend(ctx.getSource().getPlayerOrException()))))
                .then(Commands.literal("screen").requires(src -> src.hasPermission(2))
                        .executes(ctx -> screen(ctx, "refresh", ""))
                        .then(Commands.argument("action", StringArgumentType.word())
                                .executes(ctx -> screen(ctx, StringArgumentType.getString(ctx, "action"), ""))
                                .then(Commands.argument("skill", StringArgumentType.string())
                                        .executes(ctx -> screen(ctx, StringArgumentType.getString(ctx, "action"), StringArgumentType.getString(ctx, "skill")))))));
    }

    private static int reply(CommandContext<CommandSourceStack> ctx, SoulActions.Result result) {
        Component message = Component.translatable(result.key(), result.args().toArray());
        if (result.ok()) ctx.getSource().sendSuccess(() -> message, true);
        else ctx.getSource().sendFailure(message);
        return result.ok() ? 1 : 0;
    }

    private static int screen(CommandContext<CommandSourceStack> ctx, String action, String skill) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        SoulActions.Result result = SoulPayloads.apply(player, new SoulPayloads.Action(action, skill));
        SoulView view = SoulView.of(player).withMessage(Optional.ofNullable(result).map(SoulView.Message::of));
        String json = SoulView.CODEC.encodeStart(player.registryAccess().createSerializationContext(JsonOps.INSTANCE), view)
                .result().map(Object::toString).orElse("{}");
        ctx.getSource().sendSuccess(() -> Component.literal(json), false);
        return result == null || result.ok() ? 1 : 0;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        Soul soul = player.getData(Rebirth.SOUL);
        Ladder ladder = Rebirth.ladder();
        ctx.getSource().sendSuccess(() -> Component.translatable("message.tensura_anotherworld.grade", soul.grade(),
                String.format(Locale.ROOT, "%.0f", ladder.bonus(soul.grade()) * 100)).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.tensura_anotherworld.locks", soul.locked().size(), ladder.locks(soul.grade()),
                soul.locked().isEmpty() ? "-" : String.join(", ", soul.locked())), false);
        ladder.next(soul.grade()).ifPresentOrElse(next -> {
            int locked = (int) soul.locked().stream().filter(TensuraBridge.skills(player)::contains).count();
            List<String> missing = Ladder.missing(next, TensuraBridge.maxEp(player), SoulActions.kills(player, next), locked, RebirthConfig.KEEP_COST.get());
            ctx.getSource().sendSuccess(() -> missing.isEmpty()
                    ? Component.translatable("message.tensura_anotherworld.ready", next.grade()).withStyle(ChatFormatting.GREEN)
                    : Component.translatable("message.tensura_anotherworld.needs", next.grade(), String.join("; ", missing)), false);
        }, () -> ctx.getSource().sendSuccess(() -> Component.translatable("message.tensura_anotherworld.top"), false));
        return soul.grade();
    }
}