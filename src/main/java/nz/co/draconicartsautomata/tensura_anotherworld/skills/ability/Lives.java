package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.registry.SkillsEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** Life itself: Asmodeus sees it, takes it and gives it; Sariel holds on to it. */
public final class Lives {
    private static final String LIFE = "SkillsLife";

    private Lives() {
    }

    /** Asmodeus sees the life force of everything within {@code range}, through walls (drawn by the owner's client: {@code LifeSightLayer}). */
    public record LifeSight(double range) implements Passive {
    }

    /** Takes {@code share} of a creature's health, at most twice the user's own maximum, and keeps it (up to three times that maximum). */
    public static Ability takeLife(double magicules, int cooldown, double range, float share) {
        return new Strikes.Simple("take_life", magicules, cooldown, use -> {
            LivingEntity u = use.user(), target = use.target(range);
            if (target == null || Strikes.untouchable(target) || Allies.isAlly(u, target)) {
                use.fail("tensura_anotherworld.ability.no_target");
                return false;
            }
            float before = target.getHealth();
            target.hurt(use.source(TensuraDamageTypes.ENERGY_DRAIN), Math.min(before * share, u.getMaxHealth() * 2));
            float had = use.instance().getOrCreateTag().getFloat(LIFE);
            float has = Math.max(had, Math.min(u.getMaxHealth() * 3, had + Math.max(0, before - target.getHealth())));
            use.instance().getOrCreateTag().putFloat(LIFE, has);
            use.instance().markDirty();
            Strikes.line(use, target.position().add(0, target.getBbHeight() / 2, 0), ParticleTypes.DAMAGE_INDICATOR);
            use.tell("tensura_anotherworld.life.held", Math.round(has));
            use.cast();
            return true;
        });
    }

    /** Gives the life kept to the ally looked at, or to the user: as much as it lacks. */
    public static Ability giveLife(double magicules, int cooldown, double range) {
        return new Strikes.Simple("give_life", magicules, cooldown, use -> {
            LivingEntity to = Craft.allyOrSelf(use, range);
            float has = use.instance().getOrCreateTag().getFloat(LIFE), given = Math.min(has, to.getMaxHealth() - to.getHealth());
            if (has <= 0 || given <= 0) {
                use.fail(has <= 0 ? "tensura_anotherworld.life.none" : "tensura_anotherworld.life.whole");
                return false;
            }
            to.setHealth(to.getHealth() + given);
            use.instance().getOrCreateTag().putFloat(LIFE, has - given);
            use.instance().markDirty();
            use.level().sendParticles(ParticleTypes.HEART, to.getX(), to.getY() + to.getBbHeight(), to.getZ(), 8, 0.4, 0.4, 0.4, 0);
            use.tell("tensura_anotherworld.life.held", Math.round(has - given));
            use.cast();
            return true;
        });
    }

    /**
     * Death turned away, once in {@code rest} ticks: the owner is left at {@code share} of their health (one heart if that is less),
     * and nothing hurts them for {@code grace} ticks. The void and commands still kill.
     */
    public static Passive secondLife(String id, float share, int rest, int grace) {
        String key = "SkillsLived/" + id;
        return new Passive() {
            @Override
            public boolean survives(LivingEntity owner, ManasSkillInstance instance, DamageSource source) {
                long now = owner.level().getGameTime();
                CompoundTag tag = instance.getOrCreateTag();
                if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || tag.contains(key) && now - tag.getLong(key) < rest) return false;
                tag.putLong(key, now);
                instance.markDirty();
                owner.setHealth(Math.max(2, owner.getMaxHealth() * share));
                IExistence existence = TensuraStorages.getExistenceFrom(owner);
                double spirit = owner.getAttribute(TensuraAttributes.MAX_SPIRITUAL_HEALTH) == null ? 0 : owner.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH);
                if (existence != null && existence.getSpiritualHealth() < Math.max(2, spirit * share)) {      // a soul worn out kills too
                    existence.setSpiritualHealth(Math.max(2, spirit * share));
                    existence.markDirty();
                }
                owner.addEffect(new MobEffectInstance(SkillsEffects.STASIS, grace, 0, false, true, true));
                if (owner.level() instanceof ServerLevel level) {
                    level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, owner.getX(), owner.getY() + 1, owner.getZ(), 80, 0.4, 0.8, 0.4, 0.4);
                    level.playSound(null, owner.blockPosition(), SoundEvents.TOTEM_USE, owner.getSoundSource(), 0.8F, 1.2F);
                }
                if (owner instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("tensura_anotherworld.life." + id), true);
                return true;
            }
        };
    }

    /** Sariel: the lower the owner's health, the harder it strikes - up to {@code most} more at the very end. */
    public static Passive hope(float most) {
        return new Passive() {
            @Override
            public float dealt(LivingEntity owner, ManasSkillInstance instance, LivingEntity target, DamageSource source, float amount) {
                return amount * (1 + most * (1 - Mth.clamp(owner.getHealth() / owner.getMaxHealth(), 0, 1)));
            }
        };
    }
}
