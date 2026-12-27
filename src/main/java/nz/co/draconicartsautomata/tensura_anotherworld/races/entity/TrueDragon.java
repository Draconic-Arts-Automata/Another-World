package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.DragonMoves;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesItems;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonFavour;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonKind;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonSky;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.LordRecords;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A True Dragon. It sleeps on its cradle and wakes when someone comes near, harming nobody who leaves it be: it may be
 * fought ({@link DragonFight}), or brought what it longs for ({@link DragonFavour}). Beaten, it leaves its factor and is an
 * egg for some days. Called by a friend, an image of it comes, fights beside them and is gone.
 *
 * <p>It goes where its fight takes it, through whatever stands in the way; it has no paths to find.
 */
public class TrueDragon extends Monster {
    /** What it is seen doing. */
    public enum Pose { ASLEEP, STANDING, FLYING, SPENT }

    /** How high it circles, and how far from its cradle it fights. */
    public static final int ALOFT = 14, ARENA = 24;
    /** How far its sky is seen, how far from its cradle a blow still counts, how near it wakes. */
    private static final int SKY = 160, FAR = 64, WAKES = 20;
    /** Sent to those who see it: it bites, sweeps its tail, breathes. */
    static final byte BITE = 70, TAIL = 71, BREATH = 72;
    public static final int BITE_TICKS = 20, TAIL_TICKS = 24, BREATH_TICKS = 60;
    private static final int DYING = 70;
    /** What it does when it fights beside a friend, for a blow: far less than at its lair. */
    private static final double CALLED = 30;

    private static final EntityDataAccessor<Byte> POSE = SynchedEntityData.defineId(TrueDragon.class, EntityDataSerializers.BYTE);
    private final DragonKind kind;
    private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final DragonFight fight;
    private final Set<UUID> angered = new HashSet<>();
    private @Nullable BlockPos home;
    private boolean fighting;
    private int alone, players = 1;
    /** Who it looks at while at peace. */
    private @Nullable Player seen;
    /** Whose call it answers, and for how long yet; null for the dragon itself. */
    private @Nullable UUID friend;
    private int leaves;

    /** For its body, on the client: 0 to 1, now and a tick ago, and when it last did each thing. */
    public float flying, flyingWas, lying, lyingWas;
    public int bitAt = -100, sweptAt = -100, breathedAt = -100;

    public TrueDragon(EntityType<? extends Monster> type, Level level, DragonKind kind) {
        super(type, level);
        this.kind = kind;
        fight = DragonFight.of(this);
        bar.setColor(kind.bar());
        noPhysics = true;
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 2000;
        bar.setVisible(false);
        base(TensuraAttributes.MAX_MAGICULE, 3_000_000);
        base(TensuraAttributes.MAX_AURA, 750_000);
        base(Attributes.ATTACK_DAMAGE, RacesConfig.DRAGON_ATTACK.get());
    }

    private void base(Holder<Attribute> attribute, double value) {
        AttributeInstance i = getAttribute(attribute);
        if (i != null) i.setBaseValue(value);
    }

    /** Its strength as an attribute; some worlds cap health at 1024, so what a blow does to it is scaled ({@link #getDamageAfterMagicAbsorb}). */
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 3000).add(Attributes.ATTACK_DAMAGE, 30).add(Attributes.ARMOR, 20)
                .add(Attributes.ARMOR_TOUGHNESS, 8).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 64);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POSE, (byte) Pose.ASLEEP.ordinal());
    }

    public DragonKind kind() {
        return kind;
    }

    public Pose pose() {
        return Pose.values()[Mth.clamp(entityData.get(POSE), 0, Pose.values().length - 1)];
    }

    void pose(Pose pose) {
        entityData.set(POSE, (byte) pose.ordinal());
    }

    /** Its cradle, or where it was first seen. */
    Vec3 home() {
        if (home == null) home = blockPosition();
        return Vec3.atBottomCenterOf(home);
    }

    public void sleepsAt(BlockPos cradle) {
        home = cradle.immutable();
    }

    /** It comes to a friend's call, for a while. */
    public void answer(ServerPlayer caller) {
        friend = caller.getUUID();
        base(Attributes.ATTACK_DAMAGE, CALLED);
        leaves = RacesConfig.DRAGON_CALL_SECONDS.get() * 20;
        fighting = true;
        fight.fly();
        pose(Pose.FLYING);
    }

    @Nullable
    ServerPlayer friend() {
        return friend != null && level().getPlayerByUUID(friend) instanceof ServerPlayer p && p.isAlive() ? p : null;
    }

    boolean image() {
        return friend != null;
    }

    boolean angeredBy(Entity e) {
        return angered.contains(e.getUUID());
    }

    // ---- what it does ----------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (image()) {
            if (--leaves <= 0 || friend() == null) vanish(level);
            else fight.tick(level);
            return;
        }
        home();
        if (tickCount == 1) base(Attributes.ATTACK_DAMAGE, RacesConfig.DRAGON_ATTACK.get());           // (one from an older world)
        if (tickCount % 10 == 0) for (ServerPlayer p : level.players()) if (p.distanceToSqr(this) < SKY * SKY) DragonSky.hold(p, kind);
        if (kind == DragonKind.STORM && random.nextInt(fighting ? 120 : 300) == 0) farBolt(level);
        if (tickCount % 100 == 0) LordRecords.of(level.getServer()).seen(this);
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
        if (fighting) {
            fight.tick(level);
            return;
        }
        rest(level);
    }

    /** At peace: it mends, sleeps, and looks at who comes near. */
    private void rest(ServerLevel level) {
        go(home(), 0.4);
        if (seen != null && seen.isAlive()) getLookControl().setLookAt(seen, 10, 40);
        if (tickCount % 20 != 0) return;
        if (getHealth() < getMaxHealth()) setHealth(getHealth() + getMaxHealth() * 0.02F);
        Player near = level.getNearestPlayer(getX(), getY(), getZ(), pose() == Pose.ASLEEP ? WAKES : WAKES * 2, EntitySelector.NO_SPECTATORS);
        seen = near;
        if (near != null) {
            alone = 0;
            if (pose() == Pose.ASLEEP) wake(near);
        } else if (++alone > 20) {
            pose(Pose.ASLEEP);
        }
    }

    private void wake(Player who) {
        pose(Pose.STANDING);
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 3, 0.7F);
        if (who instanceof ServerPlayer p) p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.dragon.wakes", getDisplayName()).withStyle(ChatFormatting.AQUA));
    }

    private void rouse(LivingEntity by) {
        if (by instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        angered.add(by.getUUID());
        if (by instanceof ServerPlayer p) DragonFavour.lose(p, kind);
        if (fighting) return;
        fighting = true;
        fight.begin();
        pose(Pose.STANDING);
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.6F);
        bar.setName(getDisplayName());
        bar.setVisible(true);
    }

    /** Nobody fights it any more: it goes home. */
    void calm() {
        fighting = false;
        angered.clear();
        fight.stop();
        pose(Pose.STANDING);
        alone = 0;
        bar.setVisible(false);
    }

    /** It is worth more against more. */
    void crowd(int fighters) {
        players = Math.max(1, fighters);
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2, getZ(), 120, 3, 1.5, 3, 0.05);
        level.sendParticles(kind.mote(), getX(), getY() + 2, getZ(), 120, 3, 1.5, 3, 0.4);
        discard();
    }

    /** Lightning somewhere about it, seen and heard only. */
    private void farBolt(ServerLevel level) {
        double a = random.nextDouble() * Math.PI * 2, far = 34 + random.nextDouble() * 40;
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.containing(home().x + Math.cos(a) * far, 0, home().z + Math.sin(a) * far));
        if (level.isLoaded(at)) bolt(level, Vec3.atBottomCenterOf(at));
    }

    static void bolt(ServerLevel level, Vec3 at) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(at);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    // ---- how it moves ----------------------------------------------------------------------------------------------

    /** Toward a place by at most {@code speed} blocks a tick. */
    void go(Vec3 to, double speed) {
        Vec3 by = to.subtract(position());
        setDeltaMovement(by.length() <= speed ? by : by.normalize().scale(speed));
    }

    /** The way it faces, in radians from +x toward +z. */
    double facing() {
        return (getYRot() + 90) * Math.PI / 180;
    }

    void face(double angle, double most) {
        setYRot((float) (DragonMoves.turn(facing(), angle, most) * 180 / Math.PI) - 90);
        yBodyRot = getYRot();
    }

    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance()) {
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(Vec3.ZERO);
        }
        calculateEntityAnimation(false);
    }

    @Override
    protected void registerGoals() {
    }

    /** Its body is turned by {@link #face}, not by where it looks. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                yBodyRot = getYRot();
            }
        };
    }

    @Override
    public int getMaxHeadYRot() {
        return 60;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    // ---- struck and spoken to --------------------------------------------------------------------------------------

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && (image() || source.is(kind.element()) || source.getEntity() == null || source.getEntity().position().distanceToSqr(home()) > FAR * FAR);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (!level().isClientSide() && source.getEntity() instanceof LivingEntity by && by != this) rouse(by);
        return super.hurt(source, amount);
    }

    @Override
    protected float getDamageAfterMagicAbsorb(DamageSource source, float amount) {
        float left = super.getDamageAfterMagicAbsorb(source, amount);
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return left;
        return left * (float) DragonMoves.share(getMaxHealth(), RacesConfig.DRAGON_HEALTH.get(), players, RacesConfig.LORD_CROWD.get());
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (fighting || image() || !isAlive()) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer p)) return InteractionResult.CONSUME;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (pose() == Pose.ASLEEP) wake(p);
        if (DragonFavour.give(p, kind, p.getItemInHand(hand))) {
            playSound(kind.voice(), 2, 1.4F);
            ((ServerLevel) level()).sendParticles(kind.mote(), p.getX(), p.getY() + 1, p.getZ(), 60, 0.6, 1, 0.6, 0.2);
        } else {
            DragonFavour.speak(p, kind);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel level && !dead) {
            fight.stop();
            pose(Pose.SPENT);
            go(position(), 0);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.5F);
            Component text = Component.translatable("message.tensura_anotherworld.dragon.beaten", getDisplayName()).withStyle(ChatFormatting.AQUA);
            for (ServerPlayer p : level.players()) {
                if (p.position().distanceToSqr(home()) > FAR * FAR) continue;
                p.sendSystemMessage(text);
                if (angeredBy(p)) Milestones.award(p, "dragon/" + kind.getSerializedName() + "_beaten");
            }
        }
        super.die(source);
    }

    /** It doesn't fall over: it breaks up into light, and the light goes to its cradle. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        level.sendParticles(kind.mote(), getX(), getY() + 2, getZ(), 4 + deathTime / 3, 2.5, 1.5, 2.5, 0.1);
        if (deathTime < DYING) return;
        for (int i = 0; i <= 40; i++) {
            Vec3 p = position().add(0, 2, 0).lerp(home().add(0, 1, 0), i / 40.0);
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.01);
        }
        level.sendParticles(ParticleTypes.FLASH, getX(), getY() + 2, getZ(), 3, 1, 1, 1, 0);
        remove(RemovalReason.KILLED);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        spawnAtLocation(new ItemStack(RacesItems.TRUE_DRAGON_FACTOR.get()));
        spawnAtLocation(new ItemStack(ElementalEntity.item("tensura:dragon_essence"), 6 + random.nextInt(5)));
        spawnAtLocation(new ItemStack(ElementalEntity.item(kind.core()), 2));
    }

    /** Its cradle is told that it is gone, or where to look for it. */
    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!(level() instanceof ServerLevel level) || getRemovalReason() == null || image()) return;
        LordRecords records = LordRecords.of(level.getServer());
        if (getRemovalReason().shouldDestroy()) records.fallen(getUUID());
        else records.seen(this);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (image()) return;
        bar.setName(getDisplayName());
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    // ---- seen ------------------------------------------------------------------------------------------------------

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case BITE -> bitAt = tickCount;
            case TAIL -> sweptAt = tickCount;
            case BREATH -> breathedAt = tickCount;
            default -> super.handleEntityEvent(id);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) return;
        flyingWas = flying;
        lyingWas = lying;
        flying = Mth.approach(flying, pose() == Pose.FLYING ? 1 : 0, 0.06F);
        lying = Mth.approach(lying, pose() == Pose.ASLEEP ? 1 : pose() == Pose.SPENT ? 0.8F : 0, 0.05F);
        if (pose() == Pose.FLYING && tickCount % 25 == 0)
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, getSoundSource(), 4, 0.7F, false);
    }

    /** Its wings and tail reach far past where it can be struck. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(9, 6, 9);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected float getSoundVolume() {
        return 3;
    }

    // ---- kept ------------------------------------------------------------------------------------------------------

    @Override
    public boolean shouldBeSaved() {
        return !image() && super.shouldBeSaved();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("Home", home.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Home")) home = BlockPos.of(tag.getLong("Home"));
        noPhysics = true;
    }
}
