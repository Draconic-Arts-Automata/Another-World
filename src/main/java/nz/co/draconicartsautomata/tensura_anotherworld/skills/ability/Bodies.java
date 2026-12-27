package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Passives that change what the owner's body is or does. */
public final class Bodies {
    private Bodies() {
    }

    /** In combat: hurt or hurting something in the last five seconds. */
    static boolean fighting(LivingEntity e) {
        return e.tickCount - e.getLastHurtByMobTimestamp() < 100 || e.tickCount - e.getLastHurtMobTimestamp() < 100;
    }

    /**
     * Haze (Amaterasu) / Probability Manipulation (Faust, Nyarlathotep): every attack, physical or magical, passes
     * through the body - only attacks on the soul (spiritual) still land. Costs {@code upkeep} a second.
     */
    public static Passive intangible(double upkeep) {
        return new Passive() {
            @Override
            public double upkeep() {
                return upkeep;
            }

            @Override
            public boolean blocks(LivingEntity owner, ManasSkillInstance instance, DamageSource source, float amount) {
                if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !Barrier.isAttack(source)) return false;
                return !((TensuraDamageSource) (Object) source).tensura$isSpiritual();
            }
        };
    }

    /** Amaterasu's sunlight and superheated flame on the owner's strikes: they burn, and hit harder by a share. */
    public static Passive searingStrikes(float share, int burnSeconds) {
        return new Passive() {
            @Override
            public float dealt(LivingEntity owner, ManasSkillInstance instance, LivingEntity target, DamageSource source, float amount) {
                if (source.getDirectEntity() != owner) return amount;
                target.igniteForSeconds(burnSeconds);
                return amount * (1 + share);
            }
        };
    }

    /**
     * Indra: the body becomes lightning - divine speed, lightning can't hurt it, and its strikes carry the bolt
     * ({@code share} more damage).
     */
    public static Passive lightningBody(double speed, float share) {
        Passive fast = Auras.attribute("lightning_body", () -> Attributes.MOVEMENT_SPEED, speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        return new Passive() {
            @Override
            public double upkeep() {
                return 100;
            }

            @Override
            public void start(LivingEntity owner, ManasSkillInstance instance) {
                fast.start(owner, instance);
            }

            @Override
            public void stop(LivingEntity owner, ManasSkillInstance instance) {
                fast.stop(owner, instance);
            }

            @Override
            public void second(LivingEntity owner, ManasSkillInstance instance) {
                fast.second(owner, instance);
                if (owner.level() instanceof ServerLevel level) {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, owner.getX(), owner.getY() + 1, owner.getZ(), 10, 0.4, 0.6, 0.4, 0.1);
                }
            }

            @Override
            public boolean blocks(LivingEntity owner, ManasSkillInstance instance, DamageSource source, float amount) {
                return source.is(DamageTypeTags.IS_LIGHTNING) || source.is(TensuraDamageTypes.LIGHTNING_ELEMENTAL) || source.is(TensuraDamageTypes.LIGHTNING);
            }

            @Override
            public float dealt(LivingEntity owner, ManasSkillInstance instance, LivingEntity target, DamageSource source, float amount) {
                if (source.getDirectEntity() != owner) return amount;
                if (owner.level() instanceof ServerLevel level) {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 20, 0.3, 0.5, 0.3, 0.2);
                }
                return amount * (1 + share);
            }
        };
    }

    /**
     * Vayu: footholds in the sky - a player who sneaks in mid-air stands on the air (no falling, no fall damage).
     */
    public static Passive skyFootholds() {
        return new Passive() {
            @Override
            public boolean ticks() {
                return true;
            }

            @Override
            public void tick(LivingEntity owner, ManasSkillInstance instance) {
                if (!(owner instanceof Player player) || player.onGround() || !player.isShiftKeyDown() || player.getAbilities().flying) return;
                Vec3 v = player.getDeltaMovement();
                if (v.y < 0) {
                    player.setDeltaMovement(v.x, 0, v.z);
                    player.hurtMarked = true;
                }
                player.resetFallDistance();
            }
        };
    }

    /**
     * Regeneration that heals {@code share} of max health a second. {@code spiritronBlocks}: Ultraspeed Regeneration
     * can't close wounds made by spiritrons (holy damage) - it pauses for five seconds after one. Tensura's own
     * no-healing states (curse, imprisonment, frost...) stop it too.
     */
    public static Passive regeneration(float share, boolean spiritronBlocks) {
        String key = "SkillsHolyWound";
        return new Passive() {
            @Override
            public void second(LivingEntity owner, ManasSkillInstance instance) {
                if (owner.getHealth() >= owner.getMaxHealth() || SkillUtils.shouldCancelHealing(owner)) return;
                if (spiritronBlocks && instance.getOrCreateTag().contains(key)
                        && owner.level().getGameTime() - instance.getOrCreateTag().getLong(key) < 100) return;
                owner.heal(owner.getMaxHealth() * share);
            }

            @Override
            public float taken(LivingEntity owner, ManasSkillInstance instance, DamageSource source, float amount) {
                if (spiritronBlocks && Barrier.isHoly(source)) instance.getOrCreateTag().putLong(key, owner.level().getGameTime());
                return amount;
            }
        };
    }

    /**
     * Satanael's Wrath: rage burns the magicules around and within into more - in a fight the owner's magicules
     * don't go down, however much is spent.
     */
    public static Passive wrathEngine() {
        return new Passive() {
            @Override
            public boolean ticks() {
                return true;
            }

            @Override
            public void tick(LivingEntity owner, ManasSkillInstance instance) {
                if (!fighting(owner)) return;
                IExistence existence = TensuraStorages.getExistenceFrom(owner);
                if (existence == null) return;
                double max = EnergyHelper.getMaxMagicule(owner);
                if (existence.getMagicule() < max) {
                    existence.setMagicule(max);
                    existence.markDirty();
                }
            }
        };
    }

    /** Satanael's self-defence: near death the owner is taken over by Wrath (Tensura's rampage) - once in a while. */
    public static Passive berserkGuard(float below, int seconds, int restSeconds) {
        String key = "SkillsBerserkAt";
        return new Passive() {
            @Override
            public float taken(LivingEntity owner, ManasSkillInstance instance, DamageSource source, float amount) {
                long now = owner.level().getGameTime();
                long last = instance.getOrCreateTag().getLong(key);
                if (owner.getHealth() - amount > owner.getMaxHealth() * below || (last > 0 && now - last < restSeconds * 20L)) return amount;
                instance.getOrCreateTag().putLong(key, now);
                owner.addEffect(new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.RAMPAGE), seconds * 20, 2));
                return amount;
            }
        };
    }

    /**
     * Orpheus (Optimist): in a fight the owner's strength climbs every second, up to {@code maxStacks} steps of
     * {@code perStack}; it falls back once the fight is over.
     */
    public static Passive optimist(double perStack, int maxStacks) {
        ResourceLocation key = Skills.id("optimist");
        String stacks = "SkillsOptimist";
        return new Passive() {
            @Override
            public void second(LivingEntity owner, ManasSkillInstance instance) {
                int n = fighting(owner) ? Math.min(maxStacks, instance.getOrCreateTag().getInt(stacks) + 1) : 0;
                instance.getOrCreateTag().putInt(stacks, n);
                AttributeInstance a = owner.getAttribute(Attributes.ATTACK_DAMAGE);
                if (a == null) return;
                if (n == 0) a.removeModifier(key);
                else a.addOrReplacePermanentModifier(new AttributeModifier(key, perStack * n, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }

            @Override
            public void stop(LivingEntity owner, ManasSkillInstance instance) {
                instance.getOrCreateTag().putInt(stacks, 0);
                AttributeInstance a = owner.getAttribute(Attributes.ATTACK_DAMAGE);
                if (a != null) a.removeModifier(key);
            }
        };
    }
}
