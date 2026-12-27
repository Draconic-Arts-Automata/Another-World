package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.DragonMoves;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Cold: a wide, short breath, ice out of the sky that leaves the ground cold, and rings of ice from the middle with gaps to stand in. */
final class FrostFight extends DragonFight {
    private static final int RINGS = 3, GAPS = 3, APART = 60, WARNED = 50;
    private static final double GAP = 0.38, SPREAD = 0.45, FAR = 17, SPEED = 0.35;

    FrostFight(TrueDragon dragon) {
        super(dragon, 0.72F, 0.93F, 1.0F);
    }

    @Override
    void aim(ServerLevel level, Vec3 floor, double way) {
        for (int side = -1; side <= 1; side += 2) ray(level, floor, way + side * SPREAD, FAR, 0.9F);
    }

    @Override
    void breath(ServerLevel level, Vec3 floor, double way, int tick) {
        if (tick % 2 == 0) for (int i = -2; i <= 2; i++) stream(level, floor, way + i * SPREAD / 2.4, FAR, 0.6);
        if (tick == 20) cold(level, floor.add(Math.cos(way) * 11, 0, Math.sin(way) * 11), 4, 120);
        if (tick % 5 != 0) return;
        dragon.playSound(SoundEvents.PLAYER_HURT_FREEZE, 2, 0.6F);
        hit(level, 0.35F, floor, e -> DragonMoves.inCone(e.getX(), e.getZ(), floor.x, floor.z, way, FAR, SPREAD));
    }

    /** Ground that chills whoever stands on it. */
    private void cold(ServerLevel level, Vec3 on, double r, int ticks) {
        patch(level, on, r, ticks, (e, centre) -> touch(e));
    }

    @Override
    void callDown(ServerLevel level, int count) {
        for (Vec3 on : marks(level, count + 2)) {
            burst(level, on, 1.9, 0.5F, SoundEvents.GLASS_BREAK);
            falls(level, on, ParticleTypes.SNOWFLAKE);
            if (dragon.getRandom().nextInt(3) == 0) cold(level, on, 2.5, 80);
        }
    }

    @Override
    int letOut(ServerLevel level) {
        for (int i = 0; i < RINGS; i++) {
            int begins = RISE + i * APART;
            double turn = dragon.getRandom().nextDouble() * Math.PI * 2;
            Set<UUID> struck = new HashSet<>();
            start(tick -> outward(level, tick - begins, turn, struck));
        }
        return RISE + (RINGS - 1) * APART + WARNED + (int) (ARENA / SPEED);
    }

    /** For a while the gaps are shown; then a ring of ice goes out from the middle, open only there. */
    private boolean outward(ServerLevel level, int tick, double turn, Set<UUID> struck) {
        if (tick < 0) return false;
        Vec3 home = dragon.home();
        double at = (tick - WARNED) * SPEED;
        if (tick % 5 == 0 && tick < WARNED + 30) {
            for (int g = 0; g < GAPS; g++) {
                for (int side = -1; side <= 1; side += 2) {
                    double a = turn + g * Math.PI * 2 / GAPS + side * GAP;
                    for (double d = 3; d < ARENA; d += 1.2) level.sendParticles(ParticleTypes.END_ROD, home.x + Math.cos(a) * d, home.y + 0.2, home.z + Math.sin(a) * d, 1, 0, 0, 0, 0);
                }
            }
        }
        if (tick < WARNED) return false;
        if (tick == WARNED) dragon.playSound(SoundEvents.GLASS_BREAK, 6, 0.5F);
        int n = 12 + (int) (at * 4);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, x = home.x + Math.cos(a) * at, z = home.z + Math.sin(a) * at;
            if (!DragonMoves.inGap(x, z, home.x, home.z, turn, GAPS, GAP)) level.sendParticles(mote(), x, home.y + 0.7, z, 2, 0.15, 0.6, 0.15, 0.01);
        }
        for (LivingEntity e : hit(level, 1.4F, home, e -> !struck.contains(e.getUUID()) && DragonMoves.passes(e.getX(), e.getZ(), home.x, home.z, at - SPEED, at)
                && !DragonMoves.inGap(e.getX(), e.getZ(), home.x, home.z, turn, GAPS, GAP))) {
            struck.add(e.getUUID());
        }
        return at > ARENA + 1;
    }

    /** Colder and colder, until it freezes. */
    @Override
    void touch(LivingEntity e) {
        if (e.canFreeze()) e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 80, e.getTicksFrozen() + 70));
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), dragon);
    }
}
