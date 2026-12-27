package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import java.util.EnumSet;
import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Caravans;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A kobold of a travelling caravan ({@link Caravans}): the trader who leads it, or one of its guards. They stand in the
 * world only while someone is near; the caravan itself is what lasts, so they are never saved.
 */
public class CaravanKobold extends AbstractVillager {
    private static final EntityDataAccessor<Boolean> GUARD = SynchedEntityData.defineId(CaravanKobold.class, EntityDataSerializers.BOOLEAN);
    private @Nullable UUID caravan;
    /** Whom a guard keeps with; where the trader is headed ({@code null}: they rest). */
    private @Nullable CaravanKobold leader;
    private @Nullable BlockPos way;

    public CaravanKobold(EntityType<? extends CaravanKobold> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GUARD, false);
    }

    /** Joins a caravan, as its trader ({@code leader} null) or a guard. */
    public void join(UUID caravan, @Nullable CaravanKobold leader) {
        this.caravan = caravan;
        this.leader = leader;
        entityData.set(GUARD, leader != null);
    }

    public boolean guard() {
        return entityData.get(GUARD);
    }

    public @Nullable UUID caravan() {
        return caravan;
    }

    /** Where the trader walks next; null to rest here. */
    public void head(@Nullable BlockPos way) {
        this.way = way;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 0.8, true));
        goalSelector.addGoal(4, new Walk());
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.35));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, CaravanKobold.class) {
            @Override
            public boolean canUse() {
                return guard() && super.canUse();
            }
        });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                e -> guard() && e instanceof Enemy && !(e instanceof Creeper)));
    }

    /** The trader walks the way; the guards keep within a few steps of the trader. */
    private final class Walk extends Goal {
        private int again;

        private Walk() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private @Nullable BlockPos goal() {
            if (!guard()) return way;
            return leader != null && leader.isAlive() && distanceToSqr(leader) > 25 ? leader.blockPosition() : null;
        }

        @Override
        public boolean canUse() {
            return !isTrading() && goal() != null;
        }

        @Override
        public void start() {
            again = 0;
        }

        @Override
        public void tick() {
            BlockPos to = goal();
            if (to == null || --again > 0 && !getNavigation().isDone()) return;
            again = 20;
            getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, guard() ? 0.6 : 0.45);
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    /** A blow against one of them is a blow against all. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && caravan != null && source.getEntity() instanceof LivingEntity foe && !(foe instanceof CaravanKobold) && canAttack(foe)) {
            for (CaravanKobold k : level().getEntitiesOfClass(CaravanKobold.class, getBoundingBox().inflate(24)))
                if (k.guard() && k.getTarget() == null && caravan.equals(k.caravan)) k.setTarget(foe);
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && caravan != null) Caravans.of(level.getServer()).fell(this);
    }

    // --- the trade ----------------------------------------------------------------------------------------------------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (guard() || !isAlive() || isTrading() || hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        if (!level().isClientSide()) {
            if (getOffers().isEmpty()) return InteractionResult.CONSUME;
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    /** Its caravan's wares, the same however often it has come into sight since the last settlement. */
    @Override
    public MerchantOffers getOffers() {
        if (level() instanceof ServerLevel level && caravan != null) {
            MerchantOffers wares = Caravans.of(level.getServer()).wares(caravan);
            if (wares != null) return wares;
        }
        return super.getOffers();
    }

    @Override
    protected void updateTrades() {
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
        if (getTradingPlayer() instanceof ServerPlayer p) Milestones.award(p, "found/travelling_caravan");
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    // --- its ways -----------------------------------------------------------------------------------------------------

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.FOX_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOLF_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOLF_DEATH;
    }

    @Override
    protected SoundEvent getTradeUpdatedSound(boolean yes) {
        return SoundEvents.FOX_AMBIENT;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.FOX_AMBIENT;
    }
}
