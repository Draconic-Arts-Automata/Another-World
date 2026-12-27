package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.SkillHelper;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.data.TensuraSkillTags;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.registry.SkillsEffects;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Holders;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Passives that change fights: what the owner's blows do, what reaches others, what the owner learns by watching. */
public final class Combat {
    /** Barrier bypass our breaker gives an attack; barriers here give way at this level (Tensura's scale). */
    public static final float BREAK_LEVEL = 2.0F;

    private Combat() {
    }

    // --- marker passives handled by the global listener below -------------------------------------------------------

    /** Abaddon: attacks disrupt spatial abilities (no teleporting away) and go through barriers, Distortion Field included. */
    public record BarrierBreaker(int blockadeSeconds) implements Passive {
    }

    /**
     * True Hero's luck for the owner and allies within {@code radius}: blows that would be lethal, or take more than
     * a third of their health, deal a quarter; allies strike luckily (Tensura's ally boost, as Chosen One gives).
     */
    public record HeroLuck(double radius) implements Passive {
        @Override
        public void second(LivingEntity owner, ManasSkillInstance instance) {
            for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
                if (e == owner || Allies.isAlly(owner, e)) {
                    e.addEffect(new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.ALLY_BOOST), 50, 0, false, false, true));
                }
            }
        }
    }

    /**
     * Lucifer's essence: the complete reproduction of an ability seen once - a skill used to hurt something within
     * {@code range} blocks of the owner (in sight) is the owner's from then on. Not ultimates, not borrowed (temporary)
     * skills, nothing Tensura marks unplunderable.
     */
    public record SightCopy(double range) implements Passive {
    }

    /** Fixation / Snow Crystal stasis: nothing hurts a creature fixed in time. */
    public static boolean inStasis(LivingEntity e) {
        return e.hasEffect(SkillsEffects.STASIS);
    }

    /** One listener for everything an ultimate does to attacks it isn't part of. */
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        DamageSource source = event.getSource();
        if (inStasis(victim) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            return;
        }
        // Raguel's amplified blow: the next one the attacker lands with its own hands
        if (source.getEntity() instanceof LivingEntity striker && source.getDirectEntity() == striker) {
            MobEffectInstance amplified = striker.getEffect(SkillsEffects.AMPLIFIED);
            if (amplified != null) {
                event.setAmount(event.getAmount() * (float) Math.pow(2, amplified.getAmplifier() + 1));
                striker.removeEffect(SkillsEffects.AMPLIFIED);
            }
        }
        TensuraDamageSource t = (TensuraDamageSource) (Object) source;
        // Abaddon's blows break barriers and space
        if (source.getEntity() instanceof LivingEntity attacker) {
            for (Holders.Active<BarrierBreaker> a : Holders.active(BarrierBreaker.class)) {
                if (a.owner() != attacker) continue;
                if (t.tensura$getBarrierBypassLevel() < BREAK_LEVEL) t.tensura$setBarrierBypassLevel(BREAK_LEVEL);
                victim.addEffect(new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.SPATIAL_BLOCKADE), a.passive().blockadeSeconds() * 20, 0));
            }
        }
        // True Hero's luck takes the worst of a blow
        for (Holders.Active<HeroLuck> a : Holders.active(HeroLuck.class)) {
            if (victim != a.owner() && (!Allies.isAlly(a.owner(), victim) || victim.distanceTo(a.owner()) > a.passive().radius())) continue;
            float amount = event.getAmount();
            if (amount >= victim.getHealth() || amount > victim.getMaxHealth() / 3) event.setAmount(amount * 0.25F);
            break;
        }
        // Lucifer sees it and has it
        ManasSkillInstance used = t.tensura$getAbilityInstance();
        if (used != null && source.getEntity() instanceof LivingEntity user) {
            for (Holders.Active<SightCopy> a : Holders.active(SightCopy.class)) {
                LivingEntity owner = a.owner();
                if (owner == user || owner.distanceTo(victim) > a.passive().range() || !owner.hasLineOfSight(victim)) continue;
                copy(owner, used);
            }
        }
    }

    private static void copy(LivingEntity owner, ManasSkillInstance seen) {
        ManasSkill skill = seen.getSkill();
        if (seen.isTemporarySkill() || seen.isSubInstance() || seen.is(TensuraSkillTags.ULTIMATE_SKILLS) || seen.is(TensuraSkillTags.NO_PLUNDERING)) return;
        if (SkillUtils.hasSkill(owner, skill)) return;
        if (SkillHelper.learnSkill(owner, skill) && owner instanceof Player player) {
            player.displayClientMessage(Component.translatable("tensura_anotherworld.lucifer.copied", skill.getName()), true);
        }
    }

    // --- passives that are the owner's own blows ----------------------------------------------------------------------

    /**
     * Deus Ex Machina's Mineral Domination: armour that isn't supernaturally reinforced (enchanted) is useless against
     * the owner - if everything the target wears is plain, its armour does nothing.
     */
    public static Passive mineralDomination() {
        return new Passive() {
            @Override
            public float dealt(LivingEntity owner, ManasSkillInstance instance, LivingEntity target, DamageSource source, float amount) {
                if (amount <= 0 || target.getArmorValue() <= 0) return amount;
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    if (!slot.isArmor()) continue;
                    ItemStack worn = target.getItemBySlot(slot);
                    if (!worn.isEmpty() && worn.isEnchanted()) return amount;
                }
                float after = CombatRules.getDamageAfterAbsorb(target, amount, source, target.getArmorValue(),
                        (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
                return after <= 0 ? amount : amount * Math.min(5F, amount / after);
            }
        };
    }

    /**
     * Susanoo's essence: energy that hits the owner is countered with their own, neutralised by {@code share} and
     * turned into the owner's magicules; and each blow steals {@code stealShare} of the target's magicules into the
     * attack.
     */
    public static Passive energyCounter(float share, double stealShare) {
        return new Passive() {
            @Override
            public float taken(LivingEntity owner, ManasSkillInstance instance, DamageSource source, float amount) {
                TensuraDamageSource t = (TensuraDamageSource) (Object) source;
                if (t.tensura$getAbilityInstance() == null && t.tensura$getElement() == null && t.tensura$getMagicType() == null) return amount;
                float countered = amount * share;
                EnergyHelper.gainMagicule(owner, countered * 20, EnergyHelper.GainType.NORMAL);
                return amount - countered;
            }

            @Override
            public float dealt(LivingEntity owner, ManasSkillInstance instance, LivingEntity target, DamageSource source, float amount) {
                double stolen = EnergyHelper.getMaxMagicule(target) * stealShare;
                if (stolen <= 0 || !EnergyHelper.drainEnergy(target, owner, stolen, false, EnergyHelper.DrainType.MAGICULE, EnergyHelper.GainType.NORMAL)) return amount;
                return amount + (float) (stolen / 100);
            }
        };
    }

    /**
     * Leviathan's essence: the degradation of an opponent's abilities, by the owner's power - enemies within
     * {@code radius} weaker than the owner are worn down in proportion (up to 80%).
     */
    public static Passive degradation(double radius) {
        return new Passive() {
            @Override
            public double upkeep() {
                return 50;
            }

            @Override
            public void second(LivingEntity owner, ManasSkillInstance instance) {
                double mine = EnergyHelper.getMaxEP(owner);
                for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
                    if (e == owner || Allies.isAlly(owner, e)) continue;
                    double theirs = EnergyHelper.getMaxEP(e);
                    if (theirs >= mine) continue;
                    int level = (int) Math.min(7, Math.floor((1 - theirs / Math.max(1, mine)) * 8));
                    if (level > 0) e.addEffect(new MobEffectInstance(SkillsEffects.DEGRADED, 50, level - 1, false, true, true));
                }
            }
        };
    }

    /** Cthulhu's Absorption: drains {@code share} of the magicules of every enemy within {@code radius} each second. */
    public static Passive absorption(double radius, double share) {
        return new Passive() {
            @Override
            public void second(LivingEntity owner, ManasSkillInstance instance) {
                for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
                    if (e == owner || Allies.isAlly(owner, e)) continue;
                    EnergyHelper.drainEnergy(e, owner, EnergyHelper.getMaxMagicule(e) * share, false, EnergyHelper.DrainType.MAGICULE, EnergyHelper.GainType.NORMAL);
                }
            }
        };
    }
}
