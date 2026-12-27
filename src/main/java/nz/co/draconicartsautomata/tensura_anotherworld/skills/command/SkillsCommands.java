package nz.co.draconicartsautomata.tensura_anotherworld.skills.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.SkillHelper;
import io.github.manasmods.tensura.race.RaceHelper;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ability.IAbility;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Manifest;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Use;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Components;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.UltimateSkill;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Unlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Ultimates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;

import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Operator / test tools (players use Tensura's skill screens and keys):
 * {@code /skills grant|revoke <targets> <ultimate>}, {@code /skills toggle <targets> <ultimate> <on>},
 * {@code /skills use <targets> <ultimate> <mode> [sneaking]} (the ability-key path: cooldown, cost, the mode),
 * {@code /skills status <targets>} (ultimates held, toggled, their carried skills, Multiple Weapons pieces live).
 */
public final class SkillsCommands {
    private SkillsCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("skills").requires(src -> src.hasPermission(2))
                .then(Commands.literal("grant").then(targets().then(ultimate().executes(ctx -> each(ctx, (e, skill) ->
                        SkillHelper.learnSkill(e, skill))))))
                .then(Commands.literal("revoke").then(targets().then(ultimate().executes(ctx -> each(ctx, (e, skill) -> {
                    if (SkillAPI.getSkillsFrom(e).getSkill(skill).isEmpty()) return false;
                    SkillAPI.getSkillsFrom(e).forgetSkill(skill);
                    return true;
                })))))
                .then(Commands.literal("toggle").then(targets().then(ultimate()
                        .then(Commands.argument("on", BoolArgumentType.bool()).executes(ctx -> each(ctx, (e, skill) -> {
                            boolean on = BoolArgumentType.getBool(ctx, "on");
                            Optional<ManasSkillInstance> held = SkillAPI.getSkillsFrom(e).getSkill(skill);
                            if (held.isEmpty() || held.get().isToggled() == on || !held.get().canBeToggled(e)) return false;
                            held.get().setToggled(on);
                            if (on) held.get().onToggleOn(e);
                            else held.get().onToggleOff(e);
                            SkillAPI.getSkillsFrom(e).markDirty();
                            return true;
                        }))))))
                .then(Commands.literal("use").then(targets().then(ultimate()
                        .then(Commands.argument("mode", IntegerArgumentType.integer(0)).executes(ctx -> use(ctx, false))
                                .then(Commands.literal("sneaking").executes(ctx -> use(ctx, true)))))))
                .then(Commands.literal("has").then(targets().then(Commands.argument("skill", ResourceLocationArgument.id()).executes(ctx -> {
                    var id = ResourceLocationArgument.getId(ctx, "skill");
                    int n = 0;
                    for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
                        if (e instanceof LivingEntity living && SkillAPI.getSkillsFrom(living).getSkill(id).isPresent()) n++;
                    }
                    int found = n;
                    ctx.getSource().sendSuccess(() -> Component.literal(id + ": held by " + found), false);
                    return n;
                }))))
                .then(Commands.literal("status").then(targets().executes(SkillsCommands::status)))
                // unlocking: Tensura's real awakening and festival gift (its own commands only set the flags), the terms met
                .then(Commands.literal("awaken").then(targets().then(Commands.literal("demon_lord").executes(ctx -> awaken(ctx, false)))
                        .then(Commands.literal("hero").executes(ctx -> awaken(ctx, true)))))
                .then(Commands.literal("gift").then(targets().executes(SkillsCommands::gift)))
                .then(Commands.literal("unlocks").then(targets().executes(SkillsCommands::unlocks)
                        // the once-a-second growth look (it runs for players; creatures and fake players don't tick it)
                        .then(Commands.literal("grow").executes(ctx -> {
                            int n = 0;
                            for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
                                if (!(e instanceof LivingEntity living)) continue;
                                java.util.List<String> got = Unlocks.check(living, Unlocks.Occasion.GROWTH);
                                ctx.getSource().sendSuccess(() -> Component.literal(e.getScoreboardName() + ": grew " + got), false);
                                n += got.size();
                            }
                            return n;
                        }))))
                // any creature's magicules (Tensura's own stat commands take players only): read, set current, or set max too
                .then(Commands.literal("magicules").then(targets().executes(ctx -> magicules(ctx, -1, false))
                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0))
                                .executes(ctx -> magicules(ctx, DoubleArgumentType.getDouble(ctx, "amount"), false))
                                .then(Commands.literal("max").executes(ctx -> magicules(ctx, DoubleArgumentType.getDouble(ctx, "amount"), true)))))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> targets() {
        return Commands.argument("targets", EntityArgument.entities());
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> ultimate() {
        return Commands.argument("ultimate", ResourceLocationArgument.id())
                .suggests((ctx, b) -> SharedSuggestionProvider.suggestResource(Ultimates.ALL.keySet().stream().map(Skills::id), b));
    }

    private static int each(CommandContext<CommandSourceStack> ctx, BiFunction<LivingEntity, ManasSkill, Boolean> action) throws CommandSyntaxException {
        var id = ResourceLocationArgument.getId(ctx, "ultimate");
        ManasSkill skill = SkillAPI.getSkillRegistry().get(id);
        if (skill == null) {
            ctx.getSource().sendFailure(Component.literal("No skill " + id));
            return 0;
        }
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (e instanceof LivingEntity living && action.apply(living, skill)) n++;
        }
        int done = n;
        ctx.getSource().sendSuccess(() -> Component.literal(id + ": " + done + " creature(s)"), false);
        return n;
    }

    /** Presses mode {@code mode} as the ability key does (activation event, cooldown, the press, the release). */
    private static int use(CommandContext<CommandSourceStack> ctx, boolean sneaking) throws CommandSyntaxException {
        int mode = IntegerArgumentType.getInteger(ctx, "mode");
        java.util.List<String> failures = new java.util.ArrayList<>();
        int n = each(ctx, (e, skill) -> {
            Optional<ManasSkillInstance> held = SkillAPI.getSkillsFrom(e).getSkill(skill);
            if (held.isEmpty()) return false;
            Use.takeFailure(e.getUUID());
            SkillStorage storage = SkillAPI.getSkillsFrom(e);
            // Tensura activates only what sits in the active preset (the skill screen puts it there): borrow slot 0
            IAbility presets = TensuraStorages.getAbilityFrom(e);
            AbilitySlot was = presets.getAbilitySlot(0);
            ManasSkill wasSkill = was == null ? null : was.getSkill();
            int wasMode = was == null ? 0 : was.getMode();
            presets.setAbilitySlot(0, skill, mode);
            boolean wasSneaking = e.isShiftKeyDown();
            e.setShiftKeyDown(sneaking);
            boolean started = storage.startHoldSkill(held.get(), 0, mode);
            if (started) storage.handleSkillRelease(held.get(), 0, mode, false);
            e.setShiftKeyDown(wasSneaking);
            presets.setAbilitySlot(0, wasSkill, wasMode);
            presets.markDirty();
            String why = Use.takeFailure(e.getUUID());
            if (why != null) failures.add(e.getScoreboardName() + " failed: " + why);
            return started && why == null;
        });
        failures.forEach(f -> ctx.getSource().sendSuccess(() -> Component.literal(f), false));
        return n;
    }

    /** Reads a creature's magicules, or (amount >= 0) sets its current magicules - and its maximum too, if {@code max}. */
    private static int magicules(CommandContext<CommandSourceStack> ctx, double amount, boolean setMax) throws CommandSyntaxException {
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (!(e instanceof LivingEntity living)) continue;
            IExistence existence = TensuraStorages.getExistenceFrom(living);
            AttributeInstance max = living.getAttribute(TensuraAttributes.MAX_MAGICULE);
            if (existence == null || max == null) continue;
            if (amount >= 0) {
                if (setMax) max.setBaseValue(max.getBaseValue() + amount - max.getValue());     // whatever else adds to it, the total is amount
                existence.setMagicule(amount);
                existence.markDirty();
            }
            String line = e.getScoreboardName() + ": magicules currently " + existence.getMagicule() + " of " + max.getValue();
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
            n++;
        }
        return n;
    }

    private static int awaken(CommandContext<CommandSourceStack> ctx, boolean hero) throws CommandSyntaxException {
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (!(e instanceof LivingEntity living)) continue;
            RaceHelper.awakening(living, hero);
            n++;
        }
        int done = n;
        ctx.getSource().sendSuccess(() -> Component.literal("awakened " + done + (hero ? " as true hero(es)" : " as true demon lord(s)")), false);
        return n;
    }

    private static int gift(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (!(e instanceof LivingEntity living)) continue;
            RaceHelper.applyHarvestFestivalGift(TensuraStorages.getExistenceFrom(living), living);
            n++;
        }
        int done = n;
        ctx.getSource().sendSuccess(() -> Component.literal("gifted " + done), false);
        return n;
    }

    /** Every ultimate's terms a creature meets now (and on which occasions they'd unlock). */
    private static int unlocks(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (!(e instanceof LivingEntity living)) continue;
            StringBuilder met = new StringBuilder();
            for (Unlocks.Term t : Unlocks.terms()) if (Unlocks.meets(living, t)) met.append(t.ultimate()).append(t.when()).append(' ');
            String line = e.getScoreboardName() + ": meets " + met.toString().trim();
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
            n++;
        }
        return n;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (!(e instanceof LivingEntity living)) continue;
            StringBuilder ultimates = new StringBuilder(), carried = new StringBuilder();
            for (ManasSkillInstance i : SkillAPI.getSkillsFrom(living).getLearnedSkills()) {
                if (i.getSkill() instanceof UltimateSkill) ultimates.append(i.getSkillId()).append(i.isToggled() ? "[on] " : " ");
                else if (i.getRemoveTime() == Components.GRANTED) carried.append(i.getSkillId()).append(' ');
            }
            String line = e.getScoreboardName() + ": ultimates " + ultimates.toString().trim() + " | carried " + carried.toString().trim()
                    + " | materialised " + Manifest.live(ctx.getSource().getServer(), living.getUUID());
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
            n++;
        }
        return n;
    }
}
