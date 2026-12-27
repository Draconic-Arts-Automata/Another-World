package nz.co.draconicartsautomata.tensura_anotherworld.nation.arena;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.event.TensuraEntityEvents;
import io.github.manasmods.tensura.event.TensuraSkillEvents;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.nations.Nations;
import nz.co.draconicartsautomata.nations.api.ContestHooks;
import nz.co.draconicartsautomata.nations.api.JobWork;
import nz.co.draconicartsautomata.nations.api.MatchHooks;
import nz.co.draconicartsautomata.nations.core.Job;
import nz.co.draconicartsautomata.nations.core.Role;
import nz.co.draconicartsautomata.nations.core.Skills;
import nz.co.draconicartsautomata.nations.match.Matches;
import nz.co.draconicartsautomata.nations.match.core.Ladder;
import nz.co.draconicartsautomata.nations.match.core.MatchRules;
import nz.co.draconicartsautomata.nations.match.core.Score;
import nz.co.draconicartsautomata.nations.world.Jobs;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.TensuraAnotherWorld;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Tournaments and the arena ({@link Matches}) in Tensura's terms: EP says how strong a fighter is, body and spirit are whole before and
 * after, and nothing lasting is taken in a match - no skill, no maximum of magicules or aura, no servant, no body. Souls are struck by
 * rivals only, the ring takes no harm from skills, and the skills a match forbids can't be used. Tensura keeps masters and servants from
 * hurting each other; rivals may ({@code races.mixin.MatchSubordinateMixin}, {@code MatchExistenceMixin}).
 */
public final class Contests implements MatchHooks {
    private Contests() {
    }

    public static void register() {
        Nations.matches(new Contests());
        StandIns.register(NeoForge.EVENT_BUS);
        Nations.contests(new ContestHooks() {                                    // craft contests: the points in the file say it all
            @Override
            public double quality(ServerPlayer player, ItemStack piece) {
                return 1;
            }
        });
        Nations.job(new Job(TensuraAnotherWorld.MOD_ID + ":arena_master", Skills.Kind.STRENGTH, Skills.Kind.AGILITY, 178, false, "sword"), Jobs.inBuilding(Contests::drill, null));
        SkillEvents.ACTIVATE_SKILL.register((skill, user, key, mode) -> forbidden(skill.get(), user) ? EventResult.interruptFalse() : EventResult.pass());
        SkillEvents.TOGGLE_SKILL.register((skill, user) -> skill.get() != null && !skill.get().isToggled() && forbidden(skill.get(), user) ? EventResult.interruptFalse() : EventResult.pass());
        TensuraEntityEvents.SPIRITUAL_HURT_EVENT.register((hurt, by, amount, a, b, source) -> stop(by != null && by != hurt && !Matches.rivals(by, hurt) && either(by, hurt)));
        TensuraEntityEvents.FORCE_TAME_EVENT.register((tamed, by, lasting) -> stop(either(tamed, by)));
        TensuraEntityEvents.POSSESSION_EVENT.register((by, body) -> stop(either(by, body)));
        TensuraEntityEvents.ENERGY_DRAIN_EVENT.register((drained, by, type, gain, amount, share) -> stop(lasting(type.get()) && either(drained, by)));
        TensuraSkillEvents.SKILL_PLUNDER.register((from, by, copies, skill) -> stop(either(from, by)));
        TensuraSkillEvents.SKILL_GRIEF_PRE.register((skill, level, user, x, y, z) -> stop(either(user, null)));
    }

    private static EventResult stop(boolean yes) {
        return yes ? EventResult.interruptFalse() : EventResult.pass();
    }

    private static boolean either(Entity a, Entity b) {
        return a != null && Matches.fighting(a) || b != null && Matches.fighting(b);
    }

    private static boolean lasting(EnergyHelper.DrainType type) {
        return switch (type) {
            case MAX_AURA, MAX_MAGICULE, MAX_EP -> true;
            default -> false;
        };
    }

    private static boolean forbidden(ManasSkillInstance skill, LivingEntity user) {
        if (skill == null || user.level().isClientSide() || !Matches.forbids(user, String.valueOf(skill.getSkillId()))) return false;
        if (user instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("message.nations.match.forbidden", skill.getDisplayName()).withStyle(ChatFormatting.RED), true);
        }
        return true;
    }

    // ---- what the framework asks -----------------------------------------------------------------------------------------

    @Override
    public double strength(LivingEntity fighter) {
        return Math.max(1, EnergyHelper.getMaxEP(fighter));
    }

    @Override
    public void likened(Mob standIn, double near, @Nullable LivingEntity against) {
        if (against != null) StandIns.liken(standIn, near, against);
    }

    @Override
    public void entered(LivingEntity fighter, MatchRules rules) {
        TensuraBridge.wholeSpirit(fighter);
    }

    @Override
    public void left(LivingEntity fighter) {
        if (fighter.isAlive()) TensuraBridge.wholeSpirit(fighter);
    }

    @Override
    public void scored(ServerPlayer player, String arena, String line, boolean won, Score before, Score after) {
        if (won) Milestones.award(player, "arena/win");
        ResourceLocation id = ResourceLocation.tryParse(arena);
        if (id == null || !id.getNamespace().equals(TensuraAnotherWorld.MOD_ID)) return;
        Matches.ARENAS.get(id).ifPresent(def -> {
            Ladder ladder = def.ladder();
            for (int i = 1; i <= ladder.tier(after.points()); i++) Milestones.award(player, "arena/" + ladder.tiers().get(i).id());
        });
    }

    // ---- the arena master -------------------------------------------------------------------------------------------------

    /** One action of the arena master: a guard on duty learns from the drill. */
    private static boolean drill(JobWork.Context ctx) {
        List<NationRecord.Citizen> guards = ctx.nation().citizens.values().stream().filter(c -> c.onDuty && c.skills != null && c.roleNow == Role.GUARD).toList();
        if (guards.isEmpty()) return false;
        NationRecord.Citizen c = guards.get(ctx.level().getRandom().nextInt(guards.size()));
        Skills.Kind kind = List.of(Skills.Kind.STRENGTH, Skills.Kind.AGILITY, Skills.Kind.ENDURANCE).get(ctx.level().getRandom().nextInt(3));
        c.skills = c.skills.with(kind, Skills.grow(c.skills.get(kind), 1));
        NationData.get(ctx.level().getServer()).setDirty();
        return true;
    }
}
