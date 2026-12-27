package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import java.util.Random;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.CaravanGoods;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * An elemental of a spirit village who deals in spirit stones ({@code data/<ns>/races/spirit_goods/}: {@code common} and
 * its element's file). Friendly to all; its wares are new every day.
 */
public class SpiritMerchant extends AbstractVillager {
    private static final EntityDataAccessor<Byte> ELEMENT = SynchedEntityData.defineId(SpiritMerchant.class, EntityDataSerializers.BYTE);
    private static final int WARES = 7, DAY = 24000;
    /** When its wares are next new. */
    private long restock;

    public SpiritMerchant(EntityType<? extends SpiritMerchant> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.ARMOR, 6);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ELEMENT, (byte) Affinity.FLAME.ordinal());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(2, new PanicGoal(this, 0.8));
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.35));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8));
    }

    public Affinity affinity() {
        return Affinity.values()[Math.floorMod(entityData.get(ELEMENT), Affinity.values().length)];
    }

    public void become(Affinity element) {
        entityData.set(ELEMENT, (byte) element.ordinal());
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("entity.tensura_anotherworld.spirit_merchant.of", Component.translatable("element.tensura_anotherworld." + affinity().getSerializedName()));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (offers != null && !isTrading() && level().getGameTime() >= restock) offers = null;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isTrading() || hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        if (!level().isClientSide()) {
            if (getOffers().isEmpty()) return InteractionResult.CONSUME;
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    protected void updateTrades() {
        restock = level().getGameTime() + DAY;
        getOffers().addAll(CaravanGoods.spirits(affinity(), WARES, new Random(getRandom().nextLong())));
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Element", affinity().getSerializedName());
        tag.putLong("Restock", restock);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        become(Affinity.byName(tag.getString("Element")).orElse(Affinity.FLAME));
        restock = tag.getLong("Restock");
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ALLAY_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ALLAY_DEATH;
    }

    @Override
    protected SoundEvent getTradeUpdatedSound(boolean yes) {
        return yes ? SoundEvents.ALLAY_ITEM_GIVEN : SoundEvents.ALLAY_ITEM_TAKEN;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.ALLAY_ITEM_GIVEN;
    }
}
