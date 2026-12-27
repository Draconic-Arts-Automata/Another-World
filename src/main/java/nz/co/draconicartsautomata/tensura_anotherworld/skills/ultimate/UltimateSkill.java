package nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate;

import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Ability;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Passive;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Use;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * An ultimate skill (Tensura's ultimate tier, which Tensura itself leaves empty), made from an {@link UltimateDef}:
 * its own abilities are its modes, its passives run while it is toggled on, and the Tensura skills it carries are
 * granted while it is held.
 */
public class UltimateSkill extends Skill {
    private final UltimateDef def;

    public UltimateSkill(UltimateDef def) {
        super(SkillType.ULTIMATE);
        this.def = def;
    }

    public UltimateDef def() {
        return def;
    }

    @Override
    public ResourceLocation getSkillIcon() {
        return Skills.id("textures/skill/" + def.id + ".png");
    }

    // --- modes: the ultimate's own abilities (one "overview" mode if it only carries skills) -------------------------

    @Override
    public int getModes(ManasSkillInstance instance) {
        return Math.max(1, def.modes.size());
    }

    @Override
    public int nextMode(LivingEntity entity, ManasSkillInstance instance, int mode, boolean reverse) {
        int n = getModes(instance);
        return reverse ? (mode + n - 1) % n : (mode + 1) % n;
    }

    @Override
    public String getModeId(ManasSkillInstance instance, int mode) {
        return mode >= 0 && mode < def.modes.size() ? def.modes.get(mode).id() : "overview";
    }

    @Override
    public double getMagiculeCost(LivingEntity entity, ManasSkillInstance instance, int mode) {
        return mode >= 0 && mode < def.modes.size() ? def.modes.get(mode).magicules() : 0;
    }

    @Override
    public void onPressed(ManasSkillInstance instance, LivingEntity entity, int keyNumber, int mode) {
        if (entity.level().isClientSide) return;
        if (mode < 0 || mode >= def.modes.size()) {
            overview(entity);
            return;
        }
        Ability ability = def.modes.get(mode);
        if (EnergyHelper.isOutOfEnergy(entity, instance, mode)) return;          // pays the cost when it can
        if (ability.use(new Use(entity, instance, mode))) {
            // ManasCore counts cooldowns down once a second; abilities give theirs in ticks
            instance.setCoolDown(Math.max(1, (ability.cooldown() + 19) / 20), mode);
            instance.addMasteryPoint(entity);
        } else {
            refund(entity, ability.magicules());
        }
    }

    private static void refund(LivingEntity entity, double magicules) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence == null || magicules <= 0 || entity.hasInfiniteMaterials()) return;
        existence.setMagicule(existence.getMagicule() + magicules);
        existence.markDirty();
    }

    /** Pressing an ultimate that has no abilities of its own lists what it carries. */
    private void overview(LivingEntity entity) {
        if (!(entity instanceof Player player)) return;
        Component carried = Components.names(def);
        player.displayClientMessage(Component.translatable("tensura_anotherworld.ultimate.carries", getName(), carried), false);
    }

    // --- toggle: the passives ----------------------------------------------------------------------------------------

    @Override
    public boolean canBeToggled(ManasSkillInstance instance, LivingEntity living) {
        return !def.passives.isEmpty();
    }

    @Override
    public void onToggleOn(ManasSkillInstance instance, LivingEntity entity) {
        for (Passive p : def.passives) p.start(entity, instance);
        Holders.add(entity);
    }

    @Override
    public void onToggleOff(ManasSkillInstance instance, LivingEntity entity) {
        for (Passive p : def.passives) p.stop(entity, instance);
    }

    /** Every tick while toggled (from {@link Holders}), for passives that move the owner. */
    void tick(ManasSkillInstance instance, LivingEntity entity) {
        for (Passive p : def.passives) if (p.ticks()) p.tick(entity, instance);
    }

    /** Once a second while toggled (from {@link Holders}): upkeep, then each passive. */
    void second(ManasSkillInstance instance, LivingEntity entity) {
        double upkeep = def.passives.stream().mapToDouble(Passive::upkeep).sum();
        if (upkeep > 0 && EnergyHelper.isOutOfEnergy(entity, 0.0, upkeep)) {
            instance.setToggled(false);
            onToggleOff(instance, entity);
            instance.markDirty();
            return;
        }
        for (Passive p : def.passives) p.second(entity, instance);
    }

    // --- held: the carried skills ------------------------------------------------------------------------------------

    @Override
    public boolean canTick(ManasSkillInstance instance, LivingEntity entity) {
        return true;
    }

    @Override
    public void onTick(ManasSkillInstance instance, LivingEntity entity) {
        if (entity.level().isClientSide) return;
        Components.ensure(entity, instance, def);
        if (instance.isToggled()) Holders.add(entity);
    }

    @Override
    public void onLearnSkill(ManasSkillInstance instance, LivingEntity entity) {
        super.onLearnSkill(instance, entity);
        if (!entity.level().isClientSide) Components.ensure(entity, instance, def);
        if (entity instanceof net.minecraft.server.level.ServerPlayer player) UltimateTrigger.ULTIMATE.get().trigger(player, def.id());
    }

    @Override
    public void onForgetSkill(ManasSkillInstance instance, LivingEntity entity) {
        super.onForgetSkill(instance, entity);
        if (instance.isToggled()) onToggleOff(instance, entity);
        if (!entity.level().isClientSide) Components.release(entity, instance);
    }

    // --- combat hooks: the passives, while toggled ------------------------------------------------------------------

    @Override
    public boolean onBeingDamaged(ManasSkillInstance instance, LivingEntity entity, DamageSource source, float amount) {
        if (!instance.isToggled()) return true;
        for (Passive p : def.passives) if (p.blocks(entity, instance, source, amount)) return false;
        return true;
    }

    @Override
    public boolean onTakenDamage(ManasSkillInstance instance, LivingEntity entity, DamageSource source, Changeable<Float> amount) {
        if (!instance.isToggled() || amount.get() == null) return true;
        float a = amount.get();
        for (Passive p : def.passives) a = p.taken(entity, instance, source, a);
        amount.set(a);
        return true;
    }

    /** False stops the death: one of the passives has turned it away. */
    @Override
    public boolean onDeath(ManasSkillInstance instance, LivingEntity entity, DamageSource source) {
        if (instance.isToggled() && !entity.level().isClientSide) for (Passive p : def.passives) if (p.survives(entity, instance, source)) return false;
        return super.onDeath(instance, entity, source);
    }

    @Override
    public boolean onDamageEntity(ManasSkillInstance instance, LivingEntity entity, LivingEntity target, DamageSource source, Changeable<Float> amount) {
        if (!instance.isToggled() || amount.get() == null) return true;
        float a = amount.get();
        for (Passive p : def.passives) a = p.dealt(entity, instance, target, source, a);
        amount.set(a);
        return true;
    }
}
