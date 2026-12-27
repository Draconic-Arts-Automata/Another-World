package nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * Ramiris of the Labyrinth, a fairy as small as she is loud. Labyrinths are her power: she is met in her own, beyond the
 * Colossus, and at the gate of every nation she has moved in with ({@link Hostess}). Nothing can hurt her, and she is
 * never saved: she is there while somebody is near.
 */
public class Ramiris extends PathfinderMob {
    private static final int STAYS = 4;
    private static final DustParticleOptions GLITTER = new DustParticleOptions(new Vector3f(0.75F, 0.6F, 1), 0.4F);
    /** Whose labyrinth she keeps here; null in her own. */
    private @Nullable UUID house;

    public Ramiris(EntityType<? extends Ramiris> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FLYING_SPEED, 0.4);
    }

    /** Settles her at a place. */
    void at(BlockPos home, @Nullable UUID house) {
        this.house = house;
        moveTo(home.getX() + 0.5, home.getY() + 0.8, home.getZ() + 0.5, getYRot(), 0);
        restrictTo(home, STAYS);
    }

    @Nullable UUID house() {
        return house;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 6, 0.2F));
        goalSelector.addGoal(2, new WaterAvoidingRandomFlyingGoal(this, 0.7));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) {
            getNavigation().stop();
            Hostess.talk(p, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() && tickCount % 6 == 0) level().addParticle(GLITTER, getRandomX(0.8), getRandomY(), getRandomZ(0.8), 0, 0, 0);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.isCreativePlayer() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
    }

    @Override
    public float getVoicePitch() {
        return 1.4F;
    }
}
