package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.core.Strength;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.core.Wish;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A wish being fulfilled: its raiders or monsters, its rival or its wounded, looked at once a second. */
final class Task {
    private static final int WAVES = 3;
    private static final int WOUNDED = 4;
    private static final int TENDS = 4;
    private static final int GIVES_UP = 30;
    /** A rival calls a greater spirit or demon only against who is about as strong as one. */
    private static final double GREATER = 100_000;

    /** What Tensura's creatures are worth in EP (its entity_existence data), sorted upwards. */
    private record Beast(double ep, Supplier<? extends EntityType<? extends Mob>> type) {
    }

    private static final List<Beast> PACK = List.of(
        new Beast(1_000, MonsterEntityTypes.HOUND_DOG),
        new Beast(2_000, MonsterEntityTypes.BARGHEST),
        new Beast(4_334, MonsterEntityTypes.GIANT_ANT),
        new Beast(6_000, MonsterEntityTypes.BLACK_SPIDER),
        new Beast(9_000, MonsterEntityTypes.KNIGHT_SPIDER),
        new Beast(10_000, MonsterEntityTypes.ARMY_WASP));
    /** Who attacks a village. */
    private static final Beast PILLAGER = new Beast(2_800, () -> EntityType.PILLAGER);
    private static final Beast VINDICATOR = new Beast(4_550, () -> EntityType.VINDICATOR);
    private static final Beast RAVAGER = new Beast(5_300, () -> EntityType.RAVAGER);
    private static final List<Beast> BEASTS = List.of(
        new Beast(3_000, MonsterEntityTypes.LEECH_LIZARD),
        new Beast(6_000, MonsterEntityTypes.BLACK_SPIDER),
        new Beast(9_000, MonsterEntityTypes.KNIGHT_SPIDER),
        new Beast(80_000, MonsterEntityTypes.ORC_LORD));

    enum State { GOING, DONE, FAILED }

    private final Wish wish;
    private final ServerLevel level;
    private final ServerPlayer player;
    private final Mob caller;
    private final Kin kin;
    private final double ep;
    private final List<Mob> foes = new ArrayList<>();
    private final Map<PersonEntity, Integer> wounded = new LinkedHashMap<>();
    private int wave;
    private int pause;
    private int noRoom;
    @Nullable
    private PersonEntity rival;
    @Nullable
    private Rite rite;
    private boolean fought;

    Task(Wish wish, ServerPlayer player, Mob caller, Kin kin) {
        this.wish = wish;
        this.player = player;
        this.level = player.serverLevel();
        this.caller = caller;
        this.kin = kin;
        this.ep = EnergyHelper.getMaxEP(player);
    }

    State second() {
        if (!caller.isAlive() || caller.isRemoved()) {
            return State.FAILED;
        }
        foes.removeIf(m -> !m.isAlive() || m.isRemoved());
        State state = switch (wish) {
            case PROTECT -> protect();
            case SLAY -> slay();
            case DUEL -> duel();
            case MEND -> mend();
        };
        for (int i = 0; i < foes.size(); i++) {
            Mob foe = foes.get(i);
            foe.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
            if (foe.getTarget() == null || !foe.getTarget().isAlive()) {
                Passing.attack(foe, wish == Wish.PROTECT ? victim(foe, i) : player);
            }
        }
        return state;
    }

    /** A third of them go for the caller, and at a village another third for whoever lives there. */
    private LivingEntity victim(Mob foe, int i) {
        if (i % 3 == 1 && kin.demon()) {
            return level.getEntitiesOfClass(PersonEntity.class, foe.getBoundingBox().inflate(32), p -> p != caller && p.isAlive() && foe.hasLineOfSight(p))
                .stream().min(Comparator.comparingDouble(foe::distanceToSqr)).<LivingEntity>map(p -> p).orElse(player);
        }
        return i % 3 == 0 ? caller : player;
    }

    private State protect() {
        if (!foes.isEmpty()) {
            return State.GOING;
        }
        if (wave >= WAVES) {
            return State.DONE;
        }
        if (pause++ < 3) {
            return State.GOING;
        }
        pause = 0;
        int most = 3 + wave;
        for (int i = 0; i < most; i++) {
            Beast beast = !kin.demon() ? fitting(PACK, ep * 0.5) : wave == WAVES - 1 && i == 0 ? RAVAGER : i % 2 == 0 ? PILLAGER : VINDICATOR;
            foe(beast, ep * 0.5, 14, 24, 1);
        }
        if (foes.isEmpty()) {
            return ++noRoom > GIVES_UP ? State.DONE : State.GOING;
        }
        wave++;
        return State.GOING;
    }

    private State slay() {
        if (fought) {
            return foes.isEmpty() ? State.DONE : State.GOING;
        }
        Mob beast = foe(fitting(BEASTS, ep * 1.2), ep * 1.2, 20, 32, 2);
        if (beast != null) {
            fought = true;
        } else if (++noRoom > GIVES_UP) {
            return State.DONE;
        }
        return State.GOING;
    }

    private State duel() {
        if (rival == null) {
            BlockPos at = Ground.open(level, caller.position(), 14, 20);
            rival = at == null ? null : Callers.person(level, "tensura_anotherworld:human", at, true);
            if (rival == null) {
                return ++noRoom > GIVES_UP ? State.DONE : State.GOING;
            }
            Callers.health(rival, 60);
            rival.setNoAi(true);
            rival.setInvulnerable(true);
            rival.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, caller.getEyePosition());
            Kin theirs = kin.demon() ? new Kin(Kin.SPIRITS.get(level.getRandom().nextInt(Kin.SPIRITS.size()))) : Kin.DEMON;
            BlockPos circle = Ground.near(level, rival.position(), 3, 5);
            rite = Rite.begin(rival, theirs, ep < GREATER ? 0 : 1, circle == null ? at : circle, 60).done(called -> {
                Rite.bind(called, rival, 3600);
                stronger(called, Math.sqrt(ep / Math.max(1, EnergyHelper.getMaxEP(called))), 4);
                foes.add(called);
                fought = true;
                Passing.attack(called, player);
            });
            return State.GOING;
        }
        if (fought && foes.isEmpty()) {
            Passing.vanish(rival);
            return State.DONE;
        }
        return rite.over() && !fought ? State.DONE : State.GOING;
    }

    private State mend() {
        if (wounded.isEmpty()) {
            String race = caller instanceof PersonEntity p ? p.identity().race() : "tensura_anotherworld:human";
            for (int i = 0; i < WOUNDED; i++) {
                BlockPos at = Ground.near(level, caller.position(), 4, 11);
                PersonEntity p = at == null ? null : Callers.person(level, race, at, false);
                if (p != null) {
                    p.setNoAi(true);
                    p.setPose(Pose.SLEEPING);
                    p.setHealth(4F);
                    wounded.put(p, 0);
                }
            }
            return wounded.isEmpty() && ++noRoom > GIVES_UP ? State.DONE : State.GOING;
        }
        boolean all = true;
        for (Map.Entry<PersonEntity, Integer> e : wounded.entrySet()) {
            PersonEntity p = e.getKey();
            if (e.getValue() >= TENDS || !p.isAlive()) {
                continue;
            }
            all = false;
            if (p.distanceToSqr(player) < 9) {
                e.setValue(e.getValue() + 1);
                level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 0.6, p.getZ(), 3, 0.4, 0.2, 0.4, 0);
                level.sendParticles(kin.particle(), p.getX(), p.getY() + 0.6, p.getZ(), 10, 0.5, 0.4, 0.5, 0);
                if (e.getValue() >= TENDS) {
                    p.setPose(Pose.STANDING);
                    p.setNoAi(false);
                    p.setHealth(p.getMaxHealth());
                }
            } else {
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, p.getX(), p.getY() + 0.5, p.getZ(), 1, 0.2, 0.1, 0.2, 0);
            }
        }
        return all ? State.DONE : State.GOING;
    }

    private static Beast fitting(List<Beast> from, double most) {
        return from.get(Strength.strongest(from.stream().mapToDouble(Beast::ep).toArray(), most));
    }

    /** @param grows how far a creature much weaker than the player is made stronger */
    @Nullable
    private Mob foe(Beast beast, double most, double least, double far, double grows) {
        BlockPos at = Ground.open(level, caller.position(), least, far);
        Mob mob = at == null ? null : beast.type.get().create(level);
        if (mob == null) {
            return null;
        }
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        stronger(mob, Math.sqrt(most / beast.ep) * grows, 8);
        Passing.mark(mob);
        if (!level.addFreshEntity(mob)) {
            return null;
        }
        foes.add(mob);
        return mob;
    }

    /** Several times the health, and somewhat harder blows, never less than it has. */
    private static void stronger(Mob mob, double times, double most) {
        double by = Math.max(1, Math.min(most, times));
        Rite.scale(mob, Attributes.MAX_HEALTH, by);
        Rite.scale(mob, Attributes.ATTACK_DAMAGE, Math.sqrt(by));
        mob.setHealth(mob.getMaxHealth());
    }

    /**
     * What a blow of its creatures does to the player, the caller or a villager. Tensura's stronger creatures fell a demon without armour
     * in two blows; here one blow takes a set share at most, so that there is a fight to be had.
     */
    float softened(Entity by, LivingEntity victim, float amount) {
        if (!(by instanceof Mob mob) || !foes.contains(mob)) {
            return amount;
        }
        double share = victim == caller ? 0.02 : wish == Wish.PROTECT ? 0.04 : 0.1;
        return Math.min(amount, (float) (victim.getMaxHealth() * share));
    }

    /** How far it is, for the line at the top of the screen. */
    Component line() {
        String key = "summons.tensura_anotherworld.progress." + (wish == Wish.PROTECT && kin.demon() ? "raid" : wish.id());
        return switch (wish) {
            case PROTECT -> Component.translatable(key, wave, WAVES, foes.size());
            case MEND -> Component.translatable(key, wounded.values().stream().filter(n -> n >= TENDS).count(), wounded.size());
            default -> Component.translatable(key);
        };
    }

    void end() {
        foes.forEach(Passing::vanish);
        wounded.keySet().forEach(Passing::vanish);
        if (rite != null) {
            rite.stop();
        }
        if (rival != null) {
            Passing.vanish(rival);
        }
    }
}
