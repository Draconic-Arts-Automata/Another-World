package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** How Avarel fights: hands that come up where you stand, a ring of voices with gaps in it, and the Quiet, from which only the lantern's light protects. */
final class AvarelFight extends AreaFight {
    static final double LIGHT = 4.5;
    private static final int FIRST = 60;
    private static final int BETWEEN = 90;
    private static final double SPEED = 0.4;
    private static final double GAP = 0.42;
    private static final int GAPS = 4;
    private static final int QUIET = 90;
    private static final Vector3f GOLD = new Vector3f(1.0F, 0.82F, 0.35F);
    private static final Vector3f PALE = new Vector3f(0.86F, 0.88F, 0.95F);

    private final Avarel avarel;
    private int next = FIRST;
    private int move;
    private int standing;
    private int called;

    AvarelFight(Avarel avarel) {
        super(avarel, 5.0);
        this.avarel = avarel;
    }

    boolean stands() {
        return standing > 0;
    }

    void tick(ServerLevel level) {
        run();
        if (standing > 0) {
            standing--;
            avarel.getNavigation().stop();
        }
        if (avarel.tickCount % 8 == 0) {
            Vec3 light = ground(level, avarel.light());
            for (int i = 0; i < 28; i++) {
                double a = i * Math.PI * 2.0 / 28;
                level.sendParticles(new DustParticleOptions(GOLD, 1.1F), light.x + Math.cos(a) * LIGHT, light.y + 0.15, light.z + Math.sin(a) * LIGHT, 1, 0, 0, 0, 0);
            }
            level.sendParticles(ParticleTypes.END_ROD, light.x, light.y + 0.8, light.z, 1, 0.1, 0.2, 0.1, 0.005);
        }
        float left = avarel.getHealth() / avarel.getMaxHealth();
        if (called < 2 && left < (called == 0 ? 0.66F : 0.33F)) {
            called++;
            avarel.say("call" + called);
            for (int i = 0; i < 3; i++) {
                double a = avarel.getRandom().nextDouble() * Math.PI * 2.0;
                Vec3 at = ground(level, avarel.position().add(Math.cos(a) * 6.0, 1.0, Math.sin(a) * 6.0));
                if (level.noCollision(avarel.getType().getDimensions().makeBoundingBox(at))) {
                    Hollow.rise(level, BlockPos.containing(at), avarel.getTarget());
                }
            }
        }
        if (--next > 0 || foes(level).isEmpty()) {
            return;
        }
        next = BETWEEN;
        switch (move++ % 4) {
            case 0, 2 -> hands(level);
            case 1 -> voices(level);
            default -> quiet(level);
        }
    }

    /** Three times, hands come out of the ground under everybody. */
    private void hands(ServerLevel level) {
        start(tick -> {
            if (tick % 16 == 0) {
                foes(level).forEach(e -> burst(level, e.position(), 2.4, 0.8F, SoundEvents.SOUL_ESCAPE.value()));
            }
            return tick >= 32;
        });
    }

    /** A ring runs outward from him; it doesn't reach whoever stands in one of its gaps, or lets it pass under them. */
    private void voices(ServerLevel level) {
        standing = 40;
        avarel.say("ask");
        double turn = avarel.getRandom().nextDouble() * Math.PI * 2.0;
        Vec3 from = ground(level, avarel.position());
        Set<UUID> struck = new HashSet<>();
        start(tick -> {
            if (tick < 40) {
                if (tick % 5 == 0) {
                    for (int g = 0; g < GAPS; g++) {
                        for (int side = -1; side <= 1; side += 2) {
                            ray(level, from, turn + g * Math.PI * 2.0 / GAPS + side * GAP, 14.0, 0.8F);
                        }
                    }
                }
                return false;
            }
            double at = (tick - 40) * SPEED;
            int n = 10 + (int) (at * 4.0);
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2.0 / n;
                if (!open(a, turn)) {
                    level.sendParticles(ParticleTypes.CLOUD, from.x + Math.cos(a) * at, from.y + 0.5, from.z + Math.sin(a) * at, 1, 0.05, 0.3, 0.05, 0.0);
                }
            }
            hit(level, 1.0F, from, e -> {
                double d = Math.hypot(e.getX() - from.x, e.getZ() - from.z);
                return d > at - 0.8 && d <= at + 0.4 && e.getY() < from.y + 1.0 && !struck.contains(e.getUUID())
                        && !open(Math.atan2(e.getZ() - from.z, e.getX() - from.x), turn);
            }).forEach(e -> struck.add(e.getUUID()));
            return at > 16.0;
        });
    }

    private static boolean open(double angle, double turn) {
        double step = Math.PI * 2.0 / GAPS;
        double off = ((angle - turn) % step + step) % step;
        return off < GAP || off > step - GAP;
    }

    /** Everything goes silent; only those in the lantern's light keep hold of themselves. */
    private void quiet(ServerLevel level) {
        standing = QUIET;
        next = BETWEEN + QUIET;
        avarel.say("quiet");
        foes(level).forEach(e -> {
            if (e instanceof ServerPlayer p) {
                p.displayClientMessage(Component.translatable("message.tensura_anotherworld.story.duel.light").withStyle(net.minecraft.ChatFormatting.GOLD), true);
            }
        });
        start(tick -> {
            if (tick < QUIET) {
                if (tick % 6 == 0) {
                    ring(level, avarel.light(), LIGHT + (QUIET - tick) * 0.12, 1.4F);
                    level.playSound(null, avarel.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, avarel.getSoundSource(), 3.0F, 0.6F + tick / 120.0F);
                }
                return false;
            }
            level.playSound(null, avarel.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, avarel.getSoundSource(), 2.0F, 0.6F);
            Vec3 light = avarel.light();
            for (LivingEntity e : foes(level)) {
                if (Math.hypot(e.getX() - light.x, e.getZ() - light.z) > LIGHT + 0.3) {
                    strike(e, 2.2F);
                }
                level.sendParticles(ParticleTypes.WHITE_ASH, e.getX(), e.getY() + 1.0, e.getZ(), 60, 2.0, 1.0, 2.0, 0.1);
            }
            return true;
        });
    }

    @Override
    List<LivingEntity> foes(ServerLevel level) {
        return level.getEntitiesOfClass(LivingEntity.class, avarel.getBoundingBox().inflate(40.0), e -> e instanceof ServerPlayer p && avarel.canAttack(p)
                && !p.isCreative() && !p.isSpectator());
    }

    @Override
    boolean strike(LivingEntity e, float share) {
        return e.hurt(avarel.damageSources().mobAttack(avarel), Math.max(5.0F, e.getMaxHealth() * Avarel.BLOW * share));
    }

    @Override
    DustParticleOptions dust(float size) {
        return new DustParticleOptions(PALE, size);
    }

    @Override
    ParticleOptions mote() {
        return ParticleTypes.SOUL;
    }
}
