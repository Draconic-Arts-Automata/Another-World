package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.DragonMoves;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LordMoves;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Lightning: a ray of it, bolts out of the sky, and the whole storm, of which only the eyes are safe. */
final class StormFight extends DragonFight {
    private static final int WARNED = 80, WAVES = 2;
    private static final double EYE = 3.5;

    StormFight(TrueDragon dragon) {
        super(dragon, 0.55F, 0.8F, 1.0F);
    }

    @Override
    void aim(ServerLevel level, Vec3 floor, double way) {
        ray(level, floor, way, 30, 0.9F);
    }

    @Override
    void breath(ServerLevel level, Vec3 floor, double way, int tick) {
        if (tick % 2 == 0) stream(level, floor, way, 30, 0.25);
        if (tick % 5 != 0) return;
        dragon.playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 2, 1.6F);
        hit(level, 0.45F, floor, e -> LordMoves.onBeam(e.getX(), e.getZ(), floor.x, floor.z, way, 30, 3));
    }

    @Override
    void callDown(ServerLevel level, int count) {
        for (Vec3 on : marks(level, count)) {
            burst(level, on, 2.3, 0.55F, SoundEvents.LIGHTNING_BOLT_IMPACT);
            start(tick -> {
                if (tick < WARNING) return false;
                TrueDragon.bolt(level, on);
                return true;
            });
        }
    }

    @Override
    int letOut(ServerLevel level) {
        for (int i = 0; i < WAVES; i++) {
            int begins = RISE + i * WARNED;
            List<Vec3> eyes = DragonMoves.eyes(3, ARENA, EYE, dragon.getRandom()::nextDouble).stream().map(s -> dragon.home().add(s.x(), 0, s.z())).toList();
            start(tick -> wave(level, tick - begins, eyes));
        }
        return RISE + WAVES * WARNED;
    }

    /** For a while the eyes are shown; then everywhere else on the floor is struck. */
    private boolean wave(ServerLevel level, int tick, List<Vec3> eyes) {
        if (tick < 0) return false;
        Vec3 home = dragon.home();
        if (tick < WARNED) {
            if (tick % 5 == 0) {
                for (Vec3 eye : eyes) {
                    for (int i = 0; i < 20; i++) {
                        double a = i * Math.PI / 10;
                        level.sendParticles(ParticleTypes.END_ROD, eye.x + Math.cos(a) * EYE, eye.y + 0.2, eye.z + Math.sin(a) * EYE, 1, 0, 0.1, 0, 0.01);
                    }
                }
                ring(level, home, ARENA, 1.6F);
                fill(level, home, ARENA, 30, 0.5);
            }
            return false;
        }
        for (int i = 0; i < 9; i++) {
            double a = dragon.getRandom().nextDouble() * Math.PI * 2, far = Math.sqrt(dragon.getRandom().nextDouble()) * ARENA;
            Vec3 at = home.add(Math.cos(a) * far, 0, Math.sin(a) * far);
            if (eyes.stream().allMatch(eye -> eye.distanceTo(at) > EYE + 1)) TrueDragon.bolt(level, at);
        }
        hit(level, 1.7F, home, e -> LordMoves.inDisc(e.getX(), e.getZ(), home.x, home.z, ARENA + 1)
                && eyes.stream().noneMatch(eye -> LordMoves.inDisc(e.getX(), e.getZ(), eye.x, eye.z, EYE + 0.3)));
        return true;
    }

    @Override
    void touch(LivingEntity e) {
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2), dragon);
    }
}
