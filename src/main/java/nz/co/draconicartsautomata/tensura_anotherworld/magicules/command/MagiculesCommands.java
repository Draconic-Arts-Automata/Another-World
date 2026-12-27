package nz.co.draconicartsautomata.tensura_anotherworld.magicules.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.serialization.JsonOps;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.network.MagiculeView;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.MonsterBirths;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.Saturation;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.SaturationTicker;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Locale;
import java.util.Map;

/**
 * {@code /magicules info [pos]} - the chunk's magicules and this mod's share of them.
 * {@code /magicules saturation set <amount> [pos]} / {@code clear [pos]} - operator tools for testing.
 * {@code /magicules conversion list} - loaded conversion rules. {@code /magicules screen} - the Magicules tab's view (testing).
 * Players see the same in the Magicules tab of the Character screen.
 */
public final class MagiculesCommands {
    private MagiculesCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("magicules")
                .then(Commands.literal("info")
                        .executes(ctx -> info(ctx, BlockPos.containing(ctx.getSource().getPosition())))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(ctx -> info(ctx, BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                .then(Commands.literal("saturation").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("set")
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0))
                                        .executes(ctx -> set(ctx, BlockPos.containing(ctx.getSource().getPosition()),
                                                DoubleArgumentType.getDouble(ctx, "amount")))
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> set(ctx, BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                        DoubleArgumentType.getDouble(ctx, "amount"))))))
                        .then(Commands.literal("clear")
                                .executes(ctx -> set(ctx, BlockPos.containing(ctx.getSource().getPosition()), 0))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> set(ctx, BlockPosArgument.getLoadedBlockPos(ctx, "pos"), 0)))))
                .then(Commands.literal("screen").requires(src -> src.hasPermission(2)).executes(ctx -> {
                    String json = MagiculeView.CODEC.encodeStart(JsonOps.INSTANCE, MagiculeView.of(ctx.getSource().getLevel(),
                            BlockPos.containing(ctx.getSource().getPosition()))).result().map(Object::toString).orElse("{}");
                    ctx.getSource().sendSuccess(() -> Component.literal(json), false);
                    return 1;
                }))
                .then(Commands.literal("conversion")
                        .then(Commands.literal("list").executes(MagiculesCommands::listConversions))));
    }

    private static int info(CommandContext<CommandSourceStack> ctx, BlockPos pos) {
        ServerLevel level = ctx.getSource().getLevel();
        LevelChunk chunk = level.getChunkAt(pos);
        Saturation saturation = chunk.getData(ModRegistries.SATURATION);
        String text = String.format(Locale.ROOT,
                "Chunk %d,%d: current %s, max %s (base %s, of which saturation %s); density at %s: %s, for births %s",
                chunk.getPos().x, chunk.getPos().z, fmt(TensuraBridge.current(chunk)), fmt(TensuraBridge.effectiveMax(chunk)),
                fmt(TensuraBridge.baseMax(chunk)), fmt(saturation.offset()), pos.toShortString(),
                fmt(TensuraBridge.density(level, pos)), fmt(MonsterBirths.density(level, chunk.getPos().x, chunk.getPos().z)));
        ctx.getSource().sendSuccess(() -> Component.literal(text), false);
        return (int) Math.min(Integer.MAX_VALUE, TensuraBridge.effectiveMax(chunk));
    }

    private static int set(CommandContext<CommandSourceStack> ctx, BlockPos pos, double amount) {
        ServerLevel level = ctx.getSource().getLevel();
        LevelChunk chunk = level.getChunkAt(pos);
        double applied = SaturationTicker.setOffset(level, chunk, amount, level.getGameTime());
        chunk.setData(ModRegistries.OTHERS_SHARE, applied);                      // as if creatures had added it
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Chunk %d,%d saturation set to %s (max now %s)", chunk.getPos().x, chunk.getPos().z, fmt(applied),
                fmt(TensuraBridge.effectiveMax(chunk)))), true);
        return (int) applied;
    }

    private static int listConversions(CommandContext<CommandSourceStack> ctx) {
        var all = Magicules.CONVERSIONS.all();
        ctx.getSource().sendSuccess(() -> Component.literal(all.size() + " conversion rule(s)"), false);
        all.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            var r = e.getValue();
            String line = String.format(Locale.ROOT, "  %s: %s -> %s at >= %s, absorbs %s%s", e.getKey(), r.from(), r.to(),
                    fmt(r.minDensity()), fmt(r.absorbs()), r.requiresAdjacent().map(a -> ", next to " + a).orElse(""));
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        });
        return all.size();
    }

    private static String fmt(double d) {
        return String.format(Locale.ROOT, "%,.0f", d);
    }
}
