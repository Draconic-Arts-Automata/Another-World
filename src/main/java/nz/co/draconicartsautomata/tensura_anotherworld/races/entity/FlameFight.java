package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import nz.co.draconicartsautomata.tensura_anotherworld.races.core.DragonMoves;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LordMoves;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Fire: a ray that leaves the ground burning, fireballs, and the floor itself burning slice by slice. */
final class FlameFight extends DragonFight {
    private static final int SLICES = 8, WAVES = 4, WARNED = 50;

    FlameFight(TrueDragon dragon) {
        super(dragon, 1.0F, 0.42F, 0.1F);
    }

    @Override
    void aim(ServerLevel level, Vec3 floor, double way) {
        ray(level, floor, way, 28, 0.9F);
    }

    @Override
    void breath(ServerLevel level, Vec3 floor, double way, int tick) {
        if (tick % 2 == 0) stream(level, floor, way, 28, 0.5);
        if (tick % 8 == 4) {
            double d = 7 + dragon.getRandom().nextDouble() * 20;
            burning(level, floor.add(Math.cos(way) * d, 0, Math.sin(way) * d), 2, 80);
        }
        if (tick % 5 != 0) return;
        dragon.playSound(SoundEvents.BLAZE_SHOOT, 3, 0.6F);
        hit(level, 0.4F, floor, e -> LordMoves.onBeam(e.getX(), e.getZ(), floor.x, floor.z, way, 28, 3.6));
    }

    /** Ground that burns whoever stands on it. */
    private void burning(ServerLevel level, Vec3 on, double r, int ticks) {
        patch(level, on, r, ticks, (e, centre) -> touch(e));
    }

    @Override
    void callDown(ServerLevel level, int count) {
        for (Vec3 on : marks(level, count)) {
            burst(level, on, 2.8, 0.55F, SoundEvents.GENERIC_EXPLODE.value());
            falls(level, on, ParticleTypes.FLAME);
            if (dragon.getRandom().nextBoolean()) burning(level, on, 2.2, 70);
        }
    }

    @Override
    int letOut(ServerLevel level) {
        double turn = dragon.getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < WAVES; i++) {
            int begins = RISE + i * WARNED, odd = i % 2;
            start(tick -> wave(level, tick - begins, turn, odd));
        }
        return RISE + WAVES * WARNED;
    }

    /** Every other slice of the floor glows, then burns; next time it is the others. */
    private boolean wave(ServerLevel level, int tick, double turn, int odd) {
        if (tick < 0) return false;
        Vec3 home = dragon.home();
        boolean burns = tick >= WARNED;
        if (!burns && tick % 5 != 0) return false;
        for (int i = 0; i < (burns ? 260 : 70); i++) {
            double a = dragon.getRandom().nextDouble() * Math.PI * 2, far = Math.sqrt(dragon.getRandom().nextDouble()) * ARENA;
            double x = home.x + Math.cos(a) * far, z = home.z + Math.sin(a) * far;
            if (DragonMoves.slice(x, z, home.x, home.z, turn, SLICES) % 2 != odd) continue;
            if (burns) level.sendParticles(ParticleTypes.FLAME, x, home.y + 0.4, z, 5, 0.2, 0.9, 0.2, 0.04);
            else mark(level, home, x, z, 1.4F);
        }
        for (int i = 0; i < SLICES; i++) ray(level, home, turn + i * Math.PI * 2 / SLICES, ARENA, 1.1F);
        if (!burns) return false;
        dragon.playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.7F);
        hit(level, 1.5F, home, e -> LordMoves.inDisc(e.getX(), e.getZ(), home.x, home.z, ARENA + 1) && DragonMoves.slice(e.getX(), e.getZ(), home.x, home.z, turn, SLICES) % 2 == odd);
        return true;
    }

    @Override
    void touch(LivingEntity e) {
        e.igniteForSeconds(4);
    }
}
