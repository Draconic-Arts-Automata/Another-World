package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import com.mojang.datafixers.util.Pair;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.summon.SummonDaemonMagic;
import io.github.manasmods.tensura.ability.magic.summon.SummonGreaterElementalMagic;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.sound.TensuraSoundEvents;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.core.Strength;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Somebody who isn't a player calls a creature, the way Tensura's summoning magic does it: a magic circle, the creature
 * rising out of it over two seconds, and a demon that obeys only who has several times its EP.
 */
final class Rite {
    /** Ticks the creature takes to rise, as in Tensura. */
    static final int RISING = 40;
    private static final List<Rite> RUNNING = new ArrayList<>();

    private final ServerLevel level;
    private final Mob caster;
    private final Kin kin;
    private final int rank;
    private final Vec3 at;
    private final int casting;
    private final CompoundTag circle = new CompoundTag();
    private Consumer<Mob> done = m -> { };
    private Runnable broken = () -> { };
    @Nullable
    private Mob rising;
    private int age;
    private boolean over;

    private Rite(Mob caster, Kin kin, int rank, BlockPos at, int casting) {
        this.level = (ServerLevel) caster.level();
        this.caster = caster;
        this.kin = kin;
        this.rank = rank;
        this.at = Vec3.atBottomCenterOf(at);
        this.casting = Math.max(1, casting);
    }

    /** @param casting ticks before the creature begins to rise */
    static Rite begin(Mob caster, Kin kin, int rank, BlockPos at, int casting) {
        Rite rite = new Rite(caster, kin, rank, at, casting);
        RUNNING.add(rite);
        return rite;
    }

    Rite done(Consumer<Mob> then) {
        this.done = then;
        return this;
    }

    Rite broken(Runnable then) {
        this.broken = then;
        return this;
    }

    static boolean casting(Mob mob) {
        return RUNNING.stream().anyMatch(r -> r.caster == mob);
    }

    static void tickAll() {
        for (Rite rite : List.copyOf(RUNNING)) {
            rite.tick();
        }
        RUNNING.removeIf(r -> r.over);
    }

    static void clear() {
        RUNNING.clear();
    }

    /** The share of the rite that is over, 0 to 1. */
    float progress() {
        return Math.min(1F, age / (float) (casting + RISING));
    }

    boolean over() {
        return over;
    }

    void stop() {
        if (!over) {
            over = true;
            if (rising != null) {
                Passing.vanish(rising);
            }
            level.playSound(null, at.x, at.y, at.z, TensuraSoundEvents.GENERIC_CAST_FAIL.get(), SoundSource.HOSTILE, 2F, 1F);
            broken.run();
        }
    }

    private void tick() {
        if (over) {
            return;
        }
        if (!caster.isAlive() || caster.isRemoved() || caster.level() != level) {
            stop();
            return;
        }
        age++;
        caster.getNavigation().stop();
        caster.getLookControl().setLookAt(at.x, at.y + 1, at.z);
        MagicCircle.castMagicCircle(3F, 30, at.add(0, 0.05, 0), kin.circle(), true, caster, circle, (ManasSkillInstance) null, 0, Pair.of(0.0, 0.0));
        if (age % 10 == 0) {
            level.sendParticles(kin.particle(), at.x, at.y + 0.3, at.z, 10, 1.2, 0.2, 1.2, 0.02);
        }
        if (age % 40 == 1) {
            caster.swing(InteractionHand.MAIN_HAND, true);
            level.playSound(null, at.x, at.y, at.z,
                kin.demon() ? TensuraSoundEvents.CAST_DARK.get() : TensuraSoundEvents.CAST_LIGHT.get(), SoundSource.NEUTRAL, 1F, 1F);
        }
        if (age == casting) {
            rising = create();
            if (rising == null) {
                stop();
            }
        } else if (age > casting && rising != null) {
            if (rising.isRemoved()) {
                rising = null;
                stop();
                return;
            }
            rising.setPos(rising.position().add(0, rising.getBbHeight() * 1.5 / RISING, 0));
            level.sendParticles(kin.particle(), rising.getX(), rising.getY() + 1, rising.getZ(), 4, 0.5, 0.8, 0.5, 0.02);
            if (age >= casting + RISING) {
                over = true;
                stands(rising);
                done.accept(rising);
            }
        }
    }

    @Nullable
    private Mob create() {
        Mob mob = kin.creature(rank).create(level);
        if (mob == null) {
            return null;
        }
        mob.setNoAi(true);
        mob.setInvulnerable(true);
        mob.noPhysics = true;
        mob.setPos(at.add(0, -1.5 * mob.getBbHeight(), 0));
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.MOB_SUMMONED, null);
        mob.lookAt(Anchor.EYES, caster.getEyePosition());
        mob.skipDropExperience();
        Passing.mark(mob);
        if (!kin.demon() && rank > 0) {
            scale(mob, Attributes.ATTACK_DAMAGE, SummonGreaterElementalMagic.CONFIG.attackMultiplier);
            scale(mob, Attributes.MAX_HEALTH, SummonGreaterElementalMagic.CONFIG.healthMultiplier);
            mob.setHealth(mob.getMaxHealth());
        }
        return level.addFreshEntity(mob) ? mob : null;
    }

    private void stands(Mob mob) {
        mob.moveTo(at.x, at.y, at.z);
        mob.noPhysics = false;
        mob.setNoAi(false);
        mob.setInvulnerable(false);
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y + 1, at.z, 2, 0.2, 0.4, 0.2, 0);
        level.playSound(null, at.x, at.y, at.z,
            kin.demon() ? TensuraSoundEvents.CAST_DARK.get() : TensuraSoundEvents.CAST_LIGHT.get(), SoundSource.NEUTRAL, 3F, 1F);
    }

    /** Binds a creature to its caller for a while; it then neither drops anything nor harms who it wasn't sent against. */
    static void bind(Mob mob, LivingEntity caller, int seconds) {
        IExistence existence = Passing.existence(mob);
        existence.setSummoner(caller.getUUID());
        existence.setSummonedSecond(seconds);
        existence.markDirty();
        mob.addTag(Passing.SERVES);
    }

    /** A demon nobody holds: it turns on its caller first. */
    static void loose(Mob mob, LivingEntity caller) {
        mob.addEffect(new MobEffectInstance(rampage(), 20 * 600, 0, false, false, false));
        Passing.attack(mob, caller);
    }

    /** Whether {@code caller} holds {@code called}, by Tensura's own numbers. A spirit always comes willingly. */
    static boolean holds(LivingEntity caller, LivingEntity called, boolean demon) {
        return !demon || Strength.obeys(EnergyHelper.getMaxEP(caller), EnergyHelper.getMaxEP(called), SummonDaemonMagic.CONFIG.obeyMultiplier);
    }

    static Holder<net.minecraft.world.effect.MobEffect> rampage() {
        return TensuraMobEffects.getReference(TensuraMobEffects.RAMPAGE);
    }

    static void scale(LivingEntity e, Holder<Attribute> attribute, double by) {
        AttributeInstance i = e.getAttribute(attribute);
        if (i != null) {
            i.setBaseValue(i.getBaseValue() * by);
        }
    }
}
