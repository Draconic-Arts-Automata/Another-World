package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LordMoves;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Starlight and weight: three thin rays at once, few but great falling stars, and a pull to the middle before the light breaks out of it. */
final class StarFight extends DragonFight {
    private static final int PULLS = 100, OUTER = 50;
    private static final double INNER = 12.5, FAN = 0.5;

    StarFight(TrueDragon dragon) {
        super(dragon, 0.78F, 0.6F, 1.0F);
    }

    @Override
    void aim(ServerLevel level, Vec3 floor, double way) {
        for (int i = -1; i <= 1; i++) ray(level, floor, way + i * FAN, 30, 0.9F);
    }

    @Override
    void breath(ServerLevel level, Vec3 floor, double way, int tick) {
        if (tick % 2 == 0) for (int i = -1; i <= 1; i++) stream(level, floor, way + i * FAN, 30, 0.1);
        if (tick % 5 != 0) return;
        dragon.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 4, 0.7F);
        hit(level, 0.45F, floor, e -> {
            for (int i = -1; i <= 1; i++) if (LordMoves.onBeam(e.getX(), e.getZ(), floor.x, floor.z, way + i * FAN, 30, 2.2)) return true;
            return false;
        });
    }

    @Override
    void callDown(ServerLevel level, int count) {
        for (Vec3 on : marks(level, count / 2)) {
            burst(level, on, 3.8, 0.8F, SoundEvents.GENERIC_EXPLODE.value());
            falls(level, on, ParticleTypes.END_ROD);
        }
    }

    @Override
    int letOut(ServerLevel level) {
        start(tick -> pull(level, tick - RISE));
        start(tick -> light(level, tick - RISE, PULLS, 0, INNER));                  // first the middle
        start(tick -> light(level, tick - RISE - PULLS, OUTER, INNER, ARENA + 1));  // then all about it
        return RISE + PULLS + OUTER;
    }

    /** All it fights are drawn to the middle, slower than one runs. */
    private boolean pull(ServerLevel level, int tick) {
        if (tick < 0) return false;
        Vec3 home = dragon.home();
        if (tick % 10 == 0) {
            for (LivingEntity e : foes(level)) {
                Vec3 in = flat(home.subtract(e.position()));
                if (near(e, home) && in.length() > 1.5 && in.length() < ARENA + 4) push(e, in.normalize().scale(0.3));
            }
        }
        if (tick % 2 == 0) {
            for (int i = 0; i < 10; i++) {
                double a = dragon.getRandom().nextDouble() * Math.PI * 2, far = 4 + dragon.getRandom().nextDouble() * ARENA;
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, home.x + Math.cos(a) * far, home.y + 0.5, home.z + Math.sin(a) * far, 0, -Math.cos(a), 0.05, -Math.sin(a), 0.6);
            }
        }
        return tick >= PULLS;
    }

    /** What will be struck is shown, from {@code in} to {@code out} blocks about the middle; then it is. */
    private boolean light(ServerLevel level, int tick, int warned, double in, double out) {
        if (tick < 0) return false;
        Vec3 home = dragon.home();
        if (tick < warned) {
            if (tick % 5 == 0) {
                ring(level, home, INNER, 1.6F);
                for (int i = 0; i < 50; i++) spot(level, home, in, out, false);
            }
            return false;
        }
        for (int i = 0; i < 160; i++) spot(level, home, in, out, true);
        dragon.playSound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.5F);
        for (LivingEntity e : hit(level, 1.6F, home, e -> LordMoves.inDisc(e.getX(), e.getZ(), home.x, home.z, out) && (in == 0 || !LordMoves.inDisc(e.getX(), e.getZ(), home.x, home.z, in))))
            push(e, new Vec3(0, 0.5, 0));
        return true;
    }

    private void spot(ServerLevel level, Vec3 home, double in, double out, boolean breaks) {
        double a = dragon.getRandom().nextDouble() * Math.PI * 2, far = Math.sqrt(in * in + dragon.getRandom().nextDouble() * (out * out - in * in));
        double x = home.x + Math.cos(a) * far, z = home.z + Math.sin(a) * far;
        if (breaks) level.sendParticles(mote(), x, home.y + 0.5, z, 3, 0.1, 1.2, 0.1, 0.08);
        else mark(level, home, x, z, 1.3F);
    }

    @Override
    void touch(LivingEntity e) {
        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), dragon);
    }
}
