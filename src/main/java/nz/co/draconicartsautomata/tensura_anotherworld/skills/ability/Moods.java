package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Mood Maker: the mood of a place, and the last few seconds taken back. */
public final class Moods {
    private static final String DREAD = "SkillsDread";

    private Moods() {
    }

    /**
     * Sets the mood of the place the user stands in for {@code seconds}, {@code radius} blocks round: courage (allies hit harder, take less, know no
     * fear) or dread (foes are afraid, weak and slow). Sneak to choose which.
     */
    public static Ability mood(double magicules, int cooldown, double radius, int seconds) {
        return new Strikes.Simple("mood", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            CompoundTag tag = use.instance().getOrCreateTag();
            if (u.isShiftKeyDown()) {
                tag.putBoolean(DREAD, !tag.getBoolean(DREAD));
                use.instance().markDirty();
                use.tell("tensura_anotherworld.mood." + (tag.getBoolean(DREAD) ? "dread" : "courage"));
                return false;                                       // choosing costs nothing
            }
            boolean dread = tag.getBoolean(DREAD);
            Vec3 at = u.position();
            Ongoing.start(use, "mood", seconds * 20, age -> {
                if (age % 20 == 0) {
                    for (LivingEntity e : u.level().getEntitiesOfClass(LivingEntity.class, net.minecraft.world.phys.AABB.ofSize(at, radius * 2, radius * 2, radius * 2))) {
                        if (e.position().distanceTo(at) > radius) continue;
                        boolean ally = e == u || Allies.isAlly(u, e);
                        if (!dread && ally) {
                            e.removeEffect(TensuraMobEffects.getReference(TensuraMobEffects.FEAR));
                            e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 50, 1, false, false, true));
                            e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 50, 0, false, false, true));
                        } else if (dread && !ally && !Strikes.untouchable(e)) {
                            e.addEffect(new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.FEAR), 50, 0, false, false, true), u);
                            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 1, false, false, true), u);
                            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0, false, false, true), u);
                        }
                    }
                }
                if (age % 5 == 0) for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8 + age * 0.01;
                    use.level().sendParticles(dread ? ParticleTypes.SOUL : ParticleTypes.WAX_ON, at.x + Math.cos(a) * radius, at.y + 0.6, at.z + Math.sin(a) * radius, 1, 0.1, 0.3, 0.1, 0);
                }
                return true;
            });
            use.tell("tensura_anotherworld.mood." + (dread ? "dread" : "courage"));
            use.cast();
            return true;
        });
    }

    /** How the owner was at one moment. */
    private record Moment(Level level, Vec3 at, float yaw, float pitch, float health, List<MobEffectInstance> effects) {
    }

    /** The owner's last {@code SECONDS}, while the ultimate is on. */
    public static final class Memory implements Passive {
        static final int SECONDS = 10;
        private static final Map<LivingEntity, Deque<Moment>> LAST = new WeakHashMap<>();

        @Override
        public void second(LivingEntity owner, ManasSkillInstance instance) {
            Deque<Moment> last = LAST.computeIfAbsent(owner, o -> new ArrayDeque<>());
            last.addLast(new Moment(owner.level(), owner.position(), owner.getYRot(), owner.getXRot(), owner.getHealth(),
                    owner.getActiveEffects().stream().map(MobEffectInstance::new).toList()));
            while (last.size() > SECONDS) last.removeFirst();
        }

        @Override
        public void stop(LivingEntity owner, ManasSkillInstance instance) {
            LAST.remove(owner);
        }
    }

    /** The last ten seconds undone: the user is back where they stood, as whole as they were, without what has befallen them since. */
    public static Ability undo(double magicules, int cooldown) {
        return new Strikes.Simple("undo", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            Deque<Moment> last = Memory.LAST.get(u);
            Moment then = last == null ? null : last.peekFirst();
            if (then == null || then.level() != u.level()) {
                use.fail("tensura_anotherworld.undo.nothing");
                return false;
            }
            if (Spacetime.blocked(use)) return false;
            for (MobEffectInstance e : List.copyOf(u.getActiveEffects())) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) u.removeEffect(e.getEffect());
            for (MobEffectInstance e : then.effects()) u.addEffect(new MobEffectInstance(e));
            u.setHealth(Math.max(u.getHealth(), Math.min(u.getMaxHealth(), then.health())));
            u.clearFire();
            Spacetime.arrive(use, use.level(), then.at());
            last.clear();
            return true;
        });
    }
}
