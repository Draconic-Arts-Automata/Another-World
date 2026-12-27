package nz.co.draconicartsautomata.tensura_anotherworld.races.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.config.ReincarnationConfig;
import io.github.manasmods.tensura.race.RaceHelper;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Elements;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.RaceAbilities;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.RaceLines;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Caravans;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Contracts;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.SpiritWorld;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Variants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/**
 * {@code /races} - operators and tests only (players use Tensura's race and evolution screens, the gates and their
 * race's ability key): {@code info}, {@code evolve} (as the evolution screen would), {@code element}, {@code settle}
 * (an elemental's once-a-second forming, for players that don't tick), {@code brood}, {@code ability} (the race ability key), {@code gate} (as using a gate
 * would), {@code variant}, {@code contract} (forms or ends one with a lord), {@code caravan}
 * (where the travelling caravans are; {@code send} one off). A player may end a contract of their own:
 * {@code /contract release <element>}.
 */
public final class RacesCommands {
    private RacesCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("contract").then(Commands.literal("release").then(Commands.argument("element", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getPlayer() == null ? List.<String>of()
                        : Contracts.of(c.getSource().getPlayer()).stream().map(Affinity::getSerializedName).toList(), b))
                .executes(RacesCommands::release))));
        dispatcher.register(Commands.literal("races").requires(src -> src.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("info").then(Commands.argument("target", EntityArgument.player()).executes(RacesCommands::info)))
                .then(Commands.literal("evolve").then(Commands.argument("target", EntityArgument.player())
                        .then(Commands.argument("race", StringArgumentType.greedyString()).executes(RacesCommands::evolve))))
                .then(Commands.literal("element").then(Commands.argument("target", EntityArgument.player())
                        .then(Commands.argument("element", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Affinity.values()).map(Affinity::getSerializedName), b))
                                .executes(RacesCommands::element))))
                .then(Commands.literal("settle").then(Commands.argument("target", EntityArgument.player()).executes(RacesCommands::settle)))
                .then(Commands.literal("brood").then(Commands.argument("target", EntityArgument.player()).executes(RacesCommands::brood)))
                .then(Commands.literal("ability").then(Commands.argument("target", EntityArgument.player()).executes(RacesCommands::ability)))
                .then(Commands.literal("gate").then(Commands.argument("target", EntityArgument.player()).executes(RacesCommands::gate)))
                .then(Commands.literal("caravan").executes(ctx -> reply(ctx, String.join(" | ", Caravans.of(ctx.getSource().getServer()).describe())))
                        .then(Commands.literal("send").executes(ctx -> reply(ctx, Caravans.of(ctx.getSource().getServer()).send(ctx.getSource().getServer().overworld())
                                ? "caravan sent" : "caravan refused: no two settlements known in reach"))))
                .then(Commands.literal("contract").then(Commands.argument("target", EntityArgument.player())
                        .then(Commands.argument("element", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Affinity.values()).map(Affinity::getSerializedName), b))
                                .executes(RacesCommands::contract))))
                .then(Commands.literal("variant").then(Commands.argument("target", EntityArgument.entity()).executes(RacesCommands::variant)
                        .then(Commands.argument("rank", StringArgumentType.word())
                                .then(Commands.argument("region", StringArgumentType.word()).executes(RacesCommands::setVariant))))));
    }

    private static int reply(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static Optional<ManasRaceInstance> race(ServerPlayer player) {
        return RaceAPI.getRaceFrom(player).getRace();
    }

    private static int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "target");
        Optional<ManasRaceInstance> race = race(p);
        if (race.isEmpty()) return reply(ctx, "race none");
        ManasRaceInstance r = race.get();
        String element = Elements.of(r).map(Affinity::getSerializedName).orElse(Elements.pending(r) ? "pending" : "none");
        String next = r.getNextEvolutions(p).stream()
                .map(e -> e.getRegistryName() + "=" + Math.round(r.getEvolutionProgress(p, e))).collect(Collectors.joining(","));
        String prev = r.getPreviousEvolutions(p).stream().map(e -> String.valueOf(e.getRegistryName())).collect(Collectors.joining(","));
        ManasRace def = r.getDefaultEvolution(p);
        String intrinsic = r.getObtainedIntrinsicSkills().stream().map(s -> String.valueOf(s.getRegistryName())).collect(Collectors.joining(","));
        List<String> starting = ConfigRegistry.getConfig(ReincarnationConfig.class).Races.startingRaces;
        long offered = RaceLines.STARTING.stream().filter(starting::contains).count();
        return reply(ctx, "race " + r.getRaceId() + " | element " + element + " | next [" + next + "] | previous [" + prev + "] | default "
                + (def == null ? "none" : def.getRegistryName()) + " | spiritual " + SpiritWorld.spiritual(p) + " | dimension "
                + p.level().dimension().location() + " | spiritual_world " + SkillUtils.inSpiritualWorld(p.level().dimension())
                + " | grove " + RaceAbilities.inGrove(p) + " | brood " + RaceAbilities.broodSize(p) + " | flying " + p.getAbilities().mayfly
                + " | intrinsic [" + intrinsic + "] | contracts " + Contracts.of(p).stream().map(Affinity::getSerializedName).toList() + " | offered " + offered + "/" + RaceLines.STARTING.size() + " | at " + p.blockPosition().toShortString());
    }

    private static int evolve(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "target");
        ManasRace target = RaceAPI.getRaceRegistry().get(ResourceLocation.parse(StringArgumentType.getString(ctx, "race")));
        Optional<ManasRaceInstance> race = race(p);
        if (target == null || race.isEmpty()) return reply(ctx, "evolve failed: unknown race");
        if (!race.get().getNextEvolutions(p).contains(target)) return reply(ctx, "evolve refused: not a next evolution");
        float progress = race.get().getEvolutionProgress(p, target);
        if (progress < 100) return reply(ctx, "evolve refused: progress " + Math.round(progress));
        return reply(ctx, RaceHelper.evolveRace(p, target, true) ? "evolved " + target.getRegistryName() : "evolve failed");
    }

    private static int element(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "target");
        Optional<Affinity> a = Affinity.byName(StringArgumentType.getString(ctx, "element"));
        Optional<ManasRaceInstance> race = race(p);
        if (a.isEmpty() || race.isEmpty()) return reply(ctx, "element failed");
        Elements.set(p, race.get(), a.get());
        return reply(ctx, "element " + a.get().getSerializedName());
    }

    private static int settle(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "target");
        Elements.tick(p);
        return info(ctx);
    }

    private static int brood(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "target");
        Optional<ManasRaceInstance> race = race(p);
        if (race.isEmpty()) return reply(ctx, "brood none");
        return reply(ctx, "brood " + RaceAbilities.brood(p, race.get()));
    }

    /** Presses the race ability key for a player. */
    private static int ability(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "target");
        return reply(ctx, "ability " + (RaceAPI.getRaceFrom(p).startHeldAbility() ? "pressed" : "refused"));
    }

    private static int gate(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "target");
        boolean went = SpiritWorld.travel(p);
        return reply(ctx, (!went ? "gate refused in " : SpiritWorld.crossing(p) ? "gate opening in " : "gate crossed to ") + p.level().dimension().location());
    }

    /** Forms a contract as a lord's offer would, or ends it if there is one. */
    private static int contract(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "target");
        Optional<Affinity> a = Affinity.byName(StringArgumentType.getString(ctx, "element"));
        if (a.isEmpty()) return reply(ctx, "contract failed");
        if (!Contracts.release(p, a.get())) Contracts.form(p, a.get());
        return reply(ctx, "contracts " + Contracts.of(p).stream().map(Affinity::getSerializedName).toList());
    }

    private static int release(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        Optional<Affinity> a = Affinity.byName(StringArgumentType.getString(ctx, "element"));
        boolean done = a.isPresent() && Contracts.release(p, a.get());
        ctx.getSource().sendSuccess(() -> done ? Component.translatable("message.tensura_anotherworld.contract.released", Contracts.name(a.get()))
                : Component.translatable("message.tensura_anotherworld.contract.none"), false);
        return done ? 1 : 0;
    }

    private static int variant(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Entity e = EntityArgument.getEntity(ctx, "target");
        return reply(ctx, e instanceof Mob mob ? "variant " + Variants.describe(mob) + " | health " + Math.round(mob.getMaxHealth()) : "variant none");
    }

    private static int setVariant(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        if (!(EntityArgument.getEntity(ctx, "target") instanceof Mob mob)) return reply(ctx, "variant none");
        try {
            Variants.Rank rank = Variants.Rank.valueOf(StringArgumentType.getString(ctx, "rank").toUpperCase(Locale.ROOT));
            Variants.Region region = Variants.Region.valueOf(StringArgumentType.getString(ctx, "region").toUpperCase(Locale.ROOT));
            Variants.apply(mob, new Variants.Variant(rank, region));
        } catch (IllegalArgumentException ex) {
            return reply(ctx, "variant failed: unknown rank or region");
        }
        return variant(ctx);
    }
}
