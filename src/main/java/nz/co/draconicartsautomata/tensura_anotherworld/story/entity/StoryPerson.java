package nz.co.draconicartsautomata.tensura_anotherworld.story.entity;

import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import nz.co.draconicartsautomata.tensura_anotherworld.story.world.Teller;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** One of the story's people, there for one player. Never saved: the {@link Teller} brings them back wherever they belong. */
public class StoryPerson extends PathfinderMob {
    private static final EntityDataAccessor<String> WHO = SynchedEntityData.defineId(StoryPerson.class, EntityDataSerializers.STRING);
    /** Has something to say: walks up to the player and shows a mark. */
    private static final EntityDataAccessor<Boolean> CALLING = SynchedEntityData.defineId(StoryPerson.class, EntityDataSerializers.BOOLEAN);
    private UUID listener;

    public StoryPerson(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setPersistenceRequired();
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WHO, "wick");
        builder.define(CALLING, false);
    }

    public void be(String who, UUID listener) {
        entityData.set(WHO, who);
        this.listener = listener;
        refreshDimensions();
    }

    public String who() {
        return entityData.get(WHO);
    }

    public boolean calling() {
        return entityData.get(CALLING);
    }

    public void call(boolean calling) {
        entityData.set(CALLING, calling);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (WHO.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return switch (who()) {
            case "wick" -> EntityDimensions.scalable(0.5F, 1.3F);
            case "dunmara" -> EntityDimensions.scalable(0.6F, 1.45F);
            case "oszra" -> EntityDimensions.scalable(0.7F, 2.2F);
            case "sedge" -> EntityDimensions.scalable(0.6F, 2.0F);
            default -> super.getDefaultDimensions(pose);
        };
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new Approach());
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.9));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7, 0.004F));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer p) {
            getNavigation().stop();
            getLookControl().setLookAt(p);
            Teller.talk(p, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public Component getName() {
        return hasCustomName() ? super.getName() : Story.name(who());
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }

    public UUID listener() {
        return listener;
    }

    /** Leaves with a little dust, wherever they stand. */
    public void leave() {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + getBbHeight() / 2, getZ(), 12, 0.25, 0.4, 0.25, 0.01);
        }
        discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            if (calling() && tickCount % 12 == 0) {
                level().addParticle(ParticleTypes.NOTE, getX(), getY() + getBbHeight() + 0.45, getZ(), 0.35, 0.0, 0.0);
            }
        } else if (tickCount > 100 && !Teller.knows(this)) {
            discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return source.isCreativePlayer() || source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL) ? super.hurt(source, amount) : false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    public void homeAt(BlockPos home) {
        restrictTo(home, 12);
    }

    /** Walks up to the player it has something to say to, and stands there. */
    private final class Approach extends Goal {
        Approach() {
            setFlags(java.util.EnumSet.of(Flag.MOVE));
        }

        private Player player() {
            return listener == null ? null : level().getPlayerByUUID(listener);
        }

        @Override
        public boolean canUse() {
            Player p = calling() ? player() : null;
            return p != null && !p.isSpectator() && distanceToSqr(p) > 9.0 && distanceToSqr(p) < 48 * 48;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return false;
        }

        @Override
        public void tick() {
            Player p = player();
            if (p != null) {
                getLookControl().setLookAt(p);
                getNavigation().moveTo(p, 1.2);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}
