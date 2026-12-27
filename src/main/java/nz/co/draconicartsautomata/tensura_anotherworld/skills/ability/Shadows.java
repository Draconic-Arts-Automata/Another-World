package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.tensura.ability.skill.extra.BodyDoubleSkill;
import io.github.manasmods.tensura.entity.human.CloneEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Tsukuyomi in the shadows: stepping through them, and a double that comes out of one. */
public final class Shadows {
    private static final int DARK = 7;
    private static final double SIGHT = 32;

    private Shadows() {
    }

    /**
     * From shadow to shadow within {@code range}: behind the creature looked at (every creature casts one), or to the place looked at if it is
     * dark there. The user's own shadow always serves to leave by.
     */
    public static Ability shadowStep(double magicules, int cooldown, double range) {
        return new Strikes.Simple("shadow_to_shadow", magicules, cooldown, use -> {
            LivingEntity u = use.user(), target = use.target(range);
            Vec3 to = null;
            if (target != null) {
                Vec3 back = Vec3.directionFromRotation(0, target.getYRot()).scale(-(target.getBbWidth() / 2 + 1));
                to = Spacetime.safeSpot(use.level(), Mth.floor(target.getX() + back.x), target.getBlockY(), Mth.floor(target.getZ() + back.z));
                if (to == null || Math.abs(to.y - target.getY()) > 4) to = target.position();
            } else {
                BlockHitResult hit = u.level().clip(new ClipContext(u.getEyePosition(), u.getEyePosition().add(u.getLookAngle().scale(range)),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, u));
                if (hit.getType() == HitResult.Type.BLOCK) {
                    BlockPos at = hit.getBlockPos().relative(hit.getDirection());
                    if (u.level().getMaxLocalRawBrightness(at) > DARK) {
                        use.fail("tensura_anotherworld.shadow.too_bright");
                        return false;
                    }
                    to = Spacetime.safeSpot(use.level(), at.getX(), at.getY(), at.getZ());
                    if (to != null && Math.abs(to.y - at.getY()) > 4) to = null;
                }
            }
            if (to == null) {
                use.fail("tensura_anotherworld.spacetime.no_footing");
                return false;
            }
            if (Spacetime.blocked(use)) return false;
            use.level().sendParticles(ParticleTypes.LARGE_SMOKE, u.getX(), u.getY() + 0.5, u.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
            Spacetime.arrive(use, use.level(), to);
            if (target != null) u.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
            return true;
        });
    }

    /** Whom a double goes for: who was looked at, else who the user struck last, else who struck the user; null if none of them is a foe. */
    private static LivingEntity foe(LivingEntity user, LivingEntity seen) {
        for (LivingEntity e : new LivingEntity[]{seen, user.getLastHurtMob(), user.getLastHurtByMob()}) if (foe(user, user, e)) return e;
        return null;
    }

    private static boolean foe(LivingEntity user, LivingEntity from, LivingEntity e) {
        return e != null && e != user && e.isAlive() && e.level() == from.level() && e.distanceToSqr(from) < SIGHT * SIGHT && !Allies.isAlly(user, e);
    }

    /** A clone keeps its target in its brain: without it there it only stands by. */
    private static void send(CloneEntity twin, LivingEntity foe) {
        if (foe != null) TensuraBridge.attack(twin, foe);
        else if (twin.getTarget() != null) TensuraBridge.dropTarget(twin);
    }

    /** A double of the user (Tensura's clone: its strength, its inborn skills, the look of its gear) fights beside it for {@code seconds}. */
    public static Ability shadowDouble(double magicules, int cooldown, int seconds) {
        return new Strikes.Simple("shadow_double", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            double energy = magicules / 2;
            CloneEntity[] made = {BodyDoubleSkill.summonClone(use.instance(), u, use.level(), energy, energy, CloneEntity.CopySkill.INTRINSIC, u.position())};
            if (made[0] == null) return false;
            CloneEntity twin = made[0];
            if (twin.getOwnerUUID() == null) twin.setOwnerUUID(u.getUUID());
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack worn = u.getItemBySlot(slot);
                if (!worn.isEmpty()) twin.addFakeItem(slot, worn.copy());
            }
            twin.setLife(seconds * 20);
            send(twin, foe(u, use.target(SIGHT)));
            Ongoing.start(use, "double", seconds * 20, age -> {
                if (age % 10 == 0 && twin.isAlive() && !foe(u, twin, twin.getTarget())) send(twin, foe(u, null));
                if (age % 4 == 0 && twin.isAlive()) use.level().sendParticles(ParticleTypes.SMOKE, twin.getX(), twin.getY() + 0.8, twin.getZ(), 4, 0.25, 0.5, 0.25, 0);
                return twin.isAlive();
            }, () -> {
                if (!twin.isRemoved()) twin.discard();
            });
            use.cast();
            return true;
        });
    }
}
