package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import nz.co.draconicartsautomata.nations.people.world.FamilyRegister;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Creatures and people that are here for one summoning only: none is ever loaded again from a saved world. */
final class Passing {
    static final String TAG = "tensura_anotherworld.passing";
    /** What obeys a person: it hurts only what it was sent against, and breaks nothing. */
    static final String SERVES = "tensura_anotherworld.serves";

    private Passing() {
    }

    static void mark(Entity e) {
        e.addTag(TAG);
    }

    static boolean is(Entity e) {
        return e.getTags().contains(TAG);
    }

    static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && !event.getLevel().isClientSide() && is(event.getEntity())) {
            gone(event.getEntity());
            event.setCanceled(true);
        }
    }

    static void onHurt(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Mob by && Gifted.friends(by, event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        if (event.getSource().getEntity() instanceof Mob mob && mob.getTags().contains(SERVES)) {
            LivingEntity victim = event.getEntity();
            LivingEntity target = mob.getTarget();
            boolean meant = victim == target || victim instanceof Enemy || victim instanceof Player && target instanceof Player
                || victim.getTags().contains(SERVES);
            if (!meant) {
                event.setCanceled(true);
            }
        }
    }

    static void onGrief(EntityMobGriefingEvent event) {
        if (event.getEntity() != null && event.getEntity().getTags().contains(SERVES)) {
            event.setCanGrief(false);
        }
    }

    /** Takes somebody out of the world, with a puff. */
    static void vanish(Entity e) {
        if (e == null || e.isRemoved()) {
            return;
        }
        if (e.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
        }
        gone(e);
        e.discard();
    }

    private static void gone(Entity e) {
        if (e instanceof PersonEntity && e.level() instanceof ServerLevel level) {
            FamilyRegister.of(level.getServer()).died(e.getUUID());
        }
    }

    /** Sends a creature at somebody, also one of Tensura's that thinks with a brain. */
    static void attack(Mob mob, LivingEntity target) {
        if (mob.getTarget() != target) {
            mob.setTarget(target);
        }
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
        }
    }

    static IExistence existence(LivingEntity e) {
        return TensuraStorages.getExistenceFrom(e);
    }
}
