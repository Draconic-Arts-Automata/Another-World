package nz.co.draconicartsautomata.tensura_anotherworld.forms.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.network.FormView;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.FormState;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.FormTicker;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.Shifts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code /form} - your form, race and active transformations. {@code /form human} - switch between your race's
 * true and human form (also a keybind). Operator: {@code /form force <targets> <form> [seconds]},
 * {@code /form clear <targets>} - force a shape onto creatures or players (curses, polymorph), {@code /form list},
 * {@code /form refresh [targets]} - re-resolve now (after a data reload), {@code /form screen} - the Form tab's view, and
 * {@code /form shift <targets> <shift>} - its shift buttons, for any creature (testing).
 */
public final class FormCommands {
    private FormCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("form")
                .executes(FormCommands::show)
                .then(Commands.literal("human").executes(ctx -> {
                    FormTicker.toggleHuman(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("screen").requires(src -> src.hasPermission(2)).executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    String json = FormView.CODEC.encodeStart(player.registryAccess().createSerializationContext(JsonOps.INSTANCE),
                            FormView.of(player)).result().map(Object::toString).orElse("{}");
                    ctx.getSource().sendSuccess(() -> Component.literal(json), false);
                    return 1;
                }))
                .then(Commands.literal("shift").requires(src -> src.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("shift", ResourceLocationArgument.id())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggestResource(Forms.SHIFTS.all().keySet(), b))
                                        .executes(ctx -> {
                                            String shift = ResourceLocationArgument.getId(ctx, "shift").toString();
                                            int n = 0;
                                            for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
                                                if (e instanceof LivingEntity living) {
                                                    Shifts.toggle(living, shift);
                                                    n++;
                                                }
                                            }
                                            return n;
                                        }))))
                .then(Commands.literal("list").executes(ctx -> {
                    Forms.FORMS.all().forEach((id, def) -> ctx.getSource().sendSuccess(() -> Component.literal("  " + id + ": "
                            + def.entity().orElse("player model") + def.scale().map(s -> ", size " + s).orElse("")), false));
                    return Forms.FORMS.all().size();
                }))
                .then(Commands.literal("force").requires(src -> src.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("form", ResourceLocationArgument.id())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggestResource(Forms.FORMS.all().keySet(), b))
                                        .executes(ctx -> force(ctx, 0))
                                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1))
                                                .executes(ctx -> force(ctx, IntegerArgumentType.getInteger(ctx, "seconds") * 20))))))
                .then(Commands.literal("refresh").requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            FormTicker.update(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.argument("targets", EntityArgument.entities()).executes(ctx -> {
                            int n = 0;
                            for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
                                if (e instanceof LivingEntity living) {
                                    FormTicker.update(living);
                                    n++;
                                }
                            }
                            return n;
                        })))
                .then(Commands.literal("clear").requires(src -> src.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.entities()).executes(ctx -> {
                            int n = 0;
                            for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
                                if (e instanceof LivingEntity living) {
                                    FormTicker.clear(living);
                                    n++;
                                }
                            }
                            int cleared = n;
                            ctx.getSource().sendSuccess(() -> Component.translatable("message.tensura_anotherworld.cleared", cleared), true);
                            return n;
                        }))));
    }

    private static int show(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        LivingEntity e = ctx.getSource().getPlayerOrException();
        FormState state = e.getData(Forms.STATE);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.tensura_anotherworld.status", state.current().orElse("-"),
                TensuraBridge.race(e).orElse("-"), state.human() ? "human" : "true",
                String.join(", ", TensuraBridge.transformations(e)), state.shift().orElse("-")), false);
        return 1;
    }

    private static int force(CommandContext<CommandSourceStack> ctx, int ticks) throws CommandSyntaxException {
        String form = ResourceLocationArgument.getId(ctx, "form").toString();
        if (Forms.form(form).isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("message.tensura_anotherworld.unknown", form));
            return 0;
        }
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (e instanceof LivingEntity living) {
                FormTicker.force(living, form, ticks);
                n++;
            }
        }
        int forced = n;
        ctx.getSource().sendSuccess(() -> Component.translatable("message.tensura_anotherworld.forced", forced, form), true);
        return n;
    }
}
