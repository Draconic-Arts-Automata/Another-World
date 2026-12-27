package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Elements;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * An elemental: a spirit of one element, born in the Spirit World (and drawn to elemental shrines). It floats, keeps
 * to itself until struck, and strikes back with its element. Lesser, medium or greater, by how much it has grown.
 */
public class ElementalEntity extends Monster {
    private static final EntityDataAccessor<Byte> ELEMENT = SynchedEntityData.defineId(ElementalEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> STAGE = SynchedEntityData.defineId(ElementalEntity.class, EntityDataSerializers.BYTE);
    /** Magicule (and a quarter as much aura) of each stage: lesser, medium, greater, lord. */
    private static final double[] MAGICULE = {3000, 12000, 90000, 600000};

    public ElementalEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
        xpReward = 10;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.FLYING_SPEED, 0.5)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ELEMENT, (byte) Affinity.FLAME.ordinal());
        builder.define(STAGE, (byte) 1);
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
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** It lets go of whom it is after. The goal that strikes back keeps its own note of whom, and would set the target again. */
    void calm() {
        targetSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning).forEach(WrappedGoal::stop);
        setLastHurtByMob(null);
        setTarget(null);
    }

    public Affinity affinity() {
        return Affinity.values()[Math.floorMod(entityData.get(ELEMENT), Affinity.values().length)];
    }

    /** 1 lesser, 2 medium, 3 greater, 4 lord. */
    public int stage() {
        return entityData.get(STAGE);
    }

    /** Makes it an elemental of an element and stage, with the strength (and Tensura EP) that goes with it. */
    public void become(Affinity affinity, int stage) {
        entityData.set(ELEMENT, (byte) affinity.ordinal());
        entityData.set(STAGE, (byte) stage);
        double m = MAGICULE[Math.max(0, Math.min(3, stage - 1))];
        base(Attributes.MAX_HEALTH, 20 + 30 * stage * stage);
        base(Attributes.ATTACK_DAMAGE, 3 + 3 * stage);
        base(Attributes.ARMOR, 2 * stage);
        base(TensuraAttributes.MAX_MAGICULE, m);
        base(TensuraAttributes.MAX_AURA, m / 4);
        setHealth(getMaxHealth());
        refreshDimensions();
    }

    private void base(Holder<Attribute> attribute, double value) {
        AttributeInstance i = getAttribute(attribute);
        if (i != null) i.setBaseValue(value);
    }

    @Override
    public float getScale() {
        return super.getScale() * (0.7F + 0.15F * stage());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STAGE.equals(key)) refreshDimensions();
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
        // the land decides (shrines and altars set their own afterwards; /summon with NBT skips this)
        float r = random.nextFloat();
        BlockPos at = blockPosition();
        become(Elements.byLand(level.getBiome(at), at, level.getLevel()), r < 0.7F ? 1 : r < 0.95F ? 2 : 3);
        return out;
    }

    @Override
    public Component getName() {
        if (hasCustomName()) return super.getName();
        return Component.translatable("entity.tensura_anotherworld.elemental." + stage(), Component.translatable("element.tensura_anotherworld." + affinity().getSerializedName()));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) strikeWith(this, affinity(), living, stage());
        return hit;
    }

    /** What an element's blow does beyond its damage. */
    static void strikeWith(LivingEntity striker, Affinity affinity, LivingEntity target, int stage) {
        int t = 40 + 20 * stage;
        switch (affinity) {
            case FLAME -> target.igniteForSeconds(2 + stage);
            case WATER -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, t, stage - 1));
            case WIND -> {                                                        // away from the striker
                double dx = striker.getX() - target.getX(), dz = striker.getZ() - target.getZ();
                if (dx * dx + dz * dz < 1.0E-4) {                                 // right above or below: the way it faces
                    dx = Math.sin(striker.getYRot() * Math.PI / 180);
                    dz = -Math.cos(striker.getYRot() * Math.PI / 180);
                }
                target.knockback(0.6 * stage, dx, dz);
            }
            case EARTH -> target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, t * 2, stage - 1));
            case SPACE -> target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 20 + 10 * stage, 0));
            case LIGHT -> target.addEffect(new MobEffectInstance(MobEffects.GLOWING, t * 2, 0));
            case DARKNESS -> target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, t, 0));
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        spawnAtLocation(new ItemStack(item("tensura:elemental_essence"), stage() + random.nextInt(2)));
        Item shard = item(shard(affinity()));
        spawnAtLocation(new ItemStack(shard, 1 + random.nextInt(Math.max(1, stage()))));
    }

    /** The shard an element leaves: Tensura's for the five it has, spirit stone for light and darkness. */
    static String shard(Affinity a) {
        return switch (a) {
            case FLAME -> "tensura:fire_elemental_shard";
            case WATER -> "tensura:water_elemental_shard";
            case WIND -> "tensura:wind_elemental_shard";
            case EARTH -> "tensura:earth_elemental_shard";
            case SPACE -> "tensura:space_elemental_shard";
            case LIGHT, DARKNESS -> RacesItems.SPIRIT_STONE.getId().toString();
        };
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Element", affinity().getSerializedName());
        tag.putByte("Stage", (byte) stage());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(ELEMENT, (byte) Affinity.byName(tag.getString("Element")).orElse(Affinity.FLAME).ordinal());
        if (tag.contains("Stage")) entityData.set(STAGE, (byte) Math.max(1, Math.min(4, tag.getByte("Stage"))));
    }
}
