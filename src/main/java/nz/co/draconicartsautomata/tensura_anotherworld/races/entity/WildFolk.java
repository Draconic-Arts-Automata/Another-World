package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import io.github.manasmods.tensura.entity.template.subclass.INameEvolution;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.WildKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * One of our races met in the wild: kobolds on the road in small bands, shy pixies that a sweet wins over, dryads who
 * mend what stands near them, insectars who fight for their ground. Each is of its race as people are (its EP, skills
 * and growth), is won over with what its kind likes, takes the orders every follower takes, and grows into its line's
 * next stage - body and all - when named.
 */
public class WildFolk extends TensuraTamableEntity implements INameEvolution {
    private static final EntityDataAccessor<String> BODY = SynchedEntityData.defineId(WildFolk.class, EntityDataSerializers.STRING);
    /** How near a wild insectar lets a stranger come. */
    private static final double GROUND = 8;
    private final WildKind kind;
    private final TagKey<Item> likes;

    public WildFolk(EntityType<? extends WildFolk> type, Level level, String name, WildKind kind) {
        super(type, level);
        this.kind = kind;
        this.likes = ItemTags.create(Races.id(name + "_likes"));
        entityData.set(BODY, kind.lines().get(0).get(0));
        if (kind.flies()) {
            moveControl = new FlyingMoveControl(this, 20, true);
            navigation = flying(level);
            setNoGravity(true);
        }
        goals();
    }

    public static AttributeSupplier.Builder attributes(WildKind kind) {
        return TensuraTamableEntity.setAttributes().add(Attributes.MAX_HEALTH, kind.health()).add(Attributes.ATTACK_DAMAGE, kind.bite())
                .add(Attributes.ARMOR, kind.armor()).add(Attributes.MOVEMENT_SPEED, kind.speed()).add(Attributes.FLYING_SPEED, 0.5)
                .add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BODY, "kobold");
    }

    private PathNavigation flying(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        return nav;
    }

    /** Set once its kind is known (the game asks for goals before that). */
    private void goals() {
        if (level().isClientSide()) return;
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        if (kind == WildKind.PIXIE) {
            goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 8, 1.0, 1.3, p -> !isTame() && !liked(p)));
        }
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(5, new TemptGoal(this, 1.1, this::isTamingFood, kind == WildKind.PIXIE) {
            @Override
            public boolean canUse() {
                return !isTame() && super.canUse();
            }
        });
        goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.2, 8, 3) {
            @Override
            public boolean canUse() {
                return !isWandering() && super.canUse();
            }
        });
        goalSelector.addGoal(8, kind.flies() ? new WaterAvoidingRandomFlyingGoal(this, 0.9) : new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
        if (kind == WildKind.INSECTAR) {
            targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::intrudes));
        }
    }

    /**
     * A stranger on a wild insectar's ground: anyone near who is no insect themselves and brings nothing it likes. One that has
     * settled (a rival hive's, a tavern's guest) lets strangers be.
     */
    private boolean intrudes(LivingEntity e) {
        return !isTame() && !isPersistenceRequired() && distanceToSqr(e) < GROUND * GROUND && !liked(e)
                && !RaceAPI.getRaceFrom(e).getRace().map(r -> r.getRaceId().getPath().contains("insect")).orElse(false);
    }

    private boolean liked(LivingEntity e) {
        return isTamingFood(e.getMainHandItem()) || isTamingFood(e.getOffhandItem());
    }

    public String body() {
        return entityData.get(BODY);
    }

    /** Makes it of a stage of its line: the body, and the race with all that goes with it. */
    private void become(String body) {
        entityData.set(BODY, body);
        if (!level().isClientSide()) RaceAPI.getRaceFrom(this).setRace(Races.id(body), false);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        List<List<String>> lines = kind.lines();
        // a band is of one kind
        int line = data instanceof Band band ? band.line : random.nextInt(lines.size());
        become(lines.get(line).get(0));
        double magicule = kind.magicule() * (0.7 + random.nextDouble() * 0.6);
        energy(TensuraAttributes.MAX_MAGICULE, magicule);
        energy(TensuraAttributes.MAX_AURA, magicule / 4);
        IExistence existence = TensuraStorages.getExistenceFrom(this);
        if (existence != null) {
            existence.setMagicule(getAttributeValue(TensuraAttributes.MAX_MAGICULE));
            existence.setAura(getAttributeValue(TensuraAttributes.MAX_AURA));
            existence.markDirty();
        }
        super.finalizeSpawn(level, difficulty, reason, data instanceof Band ? data : null);
        setHealth(getMaxHealth());
        return data instanceof Band ? data : new Band(line);
    }

    /** The others it came with: grown ones, all of its kind. */
    private static final class Band extends AgeableMob.AgeableMobGroupData {
        private final int line;

        private Band(int line) {
            super(false);
            this.line = line;
        }
    }

    private void energy(Holder<Attribute> attribute, double value) {
        AttributeInstance i = getAttribute(attribute);
        if (i != null) i.setBaseValue(value);
    }

    // --- its line -----------------------------------------------------------------------------------------------------

    @Override
    public int getMaxEvolutionState() {
        return kind.lastStage();
    }

    @Override
    public int getCurrentEvolutionState() {
        return kind.stage(body());
    }

    @Override
    public void setCurrentEvolutionState(int stage) {
        String next = kind.at(body(), stage);
        if (!next.equals(body())) become(next);
    }

    /** Named, or grown enough: the next stage of its line, and the strength for it. */
    @Override
    public void evolve() {
        int was = getCurrentEvolutionState();
        if (was >= getMaxEvolutionState()) return;
        setCurrentEvolutionState(was + 1);
        gainMaxHealth(this, kind.health());
        gainAttackDamage(this, kind.bite());
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1, getZ(), 40, 0.4, 0.6, 0.4, 0.08);
    }

    // --- its ways -----------------------------------------------------------------------------------------------------

    @Override
    public boolean isTamingFood(ItemStack stack) {
        return stack.is(likes);
    }

    @Override
    public boolean isHealingFood(ItemStack stack) {
        return isTamingFood(stack);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    public boolean isBaby() {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (kind != WildKind.DRYAD || tickCount % 100 != 0) return;           // a dryad mends its own: its master's side, or the wild things about it
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(8), LivingEntity::isAlive)) {
            boolean own = isTame() ? isOwnedBy(e) || isAlliedTo(e) : e instanceof WildFolk;
            if (own && e.getHealth() < e.getMaxHealth()) {
                e.heal(1 + getCurrentEvolutionState());
                ((ServerLevel) level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 5, 0.4, 0.4, 0.4, 0);
            }
        }
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        if (!kind.flies()) super.checkFallDamage(y, onGround, state, pos);
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("entity.tensura_anotherworld." + body());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Body", body());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        String body = tag.getString("Body");
        if (kind.bodies().contains(body)) entityData.set(BODY, body);
    }
}
