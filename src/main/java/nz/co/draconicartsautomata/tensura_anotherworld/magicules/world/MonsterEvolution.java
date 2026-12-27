package nz.co.draconicartsautomata.tensura_anotherworld.magicules.world;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Evolution;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura.TensuraBridge;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Bucketable;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/** A wild creature that has lived in dense magicules for long takes its kind's next form ({@link Evolution}). */
final class MonsterEvolution {
    private MonsterEvolution() {
    }

    /** What a creature is to become; null: nothing, or it is not one to change (somebody's, a child, one that is led or ridden). */
    static @Nullable Evolution of(Mob mob) {
        if (mob.isBaby() || mob.isLeashed() || mob.isVehicle() || mob.isPassenger() || MonsterBirths.named(mob) || mob instanceof Bucketable b && b.fromBucket()) return null;
        String id = EntityType.getKey(mob.getType()).toString();
        for (Evolution e : Magicules.EVOLUTIONS.all().values()) if (e.from().equals(id)) return e;
        return null;
    }

    /** Turns it; false while it can't (no room for the larger body, or it stands on a nation's land). */
    static boolean evolve(ServerLevel level, Mob mob, Evolution into) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.tryParse(into.to())).orElse(null);
        if (type == null || MonsterBirths.settled(level, mob.blockPosition()) || !level.noCollision(mob, type.getSpawnAABB(mob.getX(), mob.getY(), mob.getZ()))
                || !(type.create(level) instanceof Mob next)) return false;
        next.moveTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), mob.getXRot());
        MonsterBirths.common(level, next);
        EventHooks.finalizeMobSpawn(next, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.CONVERSION, null);
        if (mob.hasData(ModRegistries.BORN)) next.setData(ModRegistries.BORN, mob.getData(ModRegistries.BORN));
        if (mob.isPersistenceRequired()) next.setPersistenceRequired();
        double ep = TensuraBridge.ep(mob);
        if (next.isRemoved() || !level.addFreshEntity(next)) return false;
        if (TensuraBridge.ep(next) < ep) TensuraBridge.setEp(next, ep);          // an elite of the old kind may have had more
        mob.discard();
        level.sendParticles(ParticleTypes.WITCH, next.getX(), next.getY() + next.getBbHeight() / 2, next.getZ(), 80, next.getBbWidth(), next.getBbHeight() / 2, next.getBbWidth(), 0.1);
        next.playSound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.2F, 0.7F);
        return true;
    }
}
