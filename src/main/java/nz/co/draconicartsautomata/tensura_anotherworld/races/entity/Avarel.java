package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The man who gave names away until he had none. He can't be killed: worn out, he kneels, and the player finds the words. */
public class Avarel extends Monster {
    private static final EntityDataAccessor<Boolean> KNEELS = SynchedEntityData.defineId(Avarel.class, EntityDataSerializers.BOOLEAN);
    /** No single blow takes more than this share of his health, however strong its owner has become. */
    private static final float MOST = 0.035F;
    /** An ordinary blow of his costs this share of the victim's health, before armour. */
    static final float BLOW = 0.3F;

    private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6);
    private final AvarelFight fight = new AvarelFight(this);
    private UUID caller;
    private Vec3 light = Vec3.ZERO;

    public Avarel(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 0;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 500.0).add(Attributes.ATTACK_DAMAGE, 12.0).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 64.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 6.0).add(Attributes.STEP_HEIGHT, 1.5);
    }

    public void come(ServerPlayer caller, Vec3 light) {
        this.caller = caller.getUUID();
        this.light = light;
        setTarget(caller);
    }

    Vec3 light() {
        return light;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KNEELS, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return !kneels() && !fight.stands() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !kneels() && !fight.stands() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 32.0F));
    }

    public boolean kneels() {
        return entityData.get(KNEELS);
    }

    private void kneel() {
        if (level().isClientSide() || kneels()) {
            return;
        }
        entityData.set(KNEELS, true);
        fight.stop();
        setTarget(null);
        getNavigation().stop();
        bar.removeAllPlayers();
        playSound(SoundEvents.BELL_RESONATE, 2.0F, 0.6F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide() && (kneels() || source.getEntity() == null)) {
            return false;
        }
        return super.hurt(source, Math.min(amount, getMaxHealth() * MOST));
    }

    @Override
    public void setHealth(float health) {
        if (health <= 1.0F && caller != null) {
            super.setHealth(1.0F);
            kneel();
        } else {
            super.setHealth(caller != null && health < getHealth() ? Math.max(health, getHealth() - getMaxHealth() * MOST) : health);
        }
    }

    @Override
    public void die(DamageSource source) {
        kneel();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        return target instanceof LivingEntity e && fight.strike(e, 0.7F);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return target instanceof Player && !kneels() && super.canAttack(target);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (kneels()) {
            if (tickCount % 10 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.4, getZ(), 3, 0.5, 0.6, 0.5, 0.02);
            }
            return;
        }
        if (caller != null && getTarget() == null && level.getPlayerByUUID(caller) instanceof ServerPlayer p && canAttack(p)) {
            setTarget(p);
        }
        bar.setName(getDisplayName());
        bar.setProgress(getHealth() / getMaxHealth());
        fight.tick(level);
    }

    void say(String line) {
        if (caller != null && level().getPlayerByUUID(caller) instanceof ServerPlayer p) {
            p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.story.duel." + line).withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
        }
    }

    public void leave() {
        bar.removeAllPlayers();
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 1.3, getZ(), 80, 0.4, 1.0, 0.4, 0.05);
        }
        discard();
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (!kneels()) {
            bar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public Component getName() {
        return hasCustomName() ? super.getName() : Story.name("avarel");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_CLUSTER_HIT;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
