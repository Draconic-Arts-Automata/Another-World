package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.ContractTerms;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesItems;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Contracts;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.LordRecords;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * An elemental lord: the great power of a Spirit World region, met at its altar. A demon-lord-class fight
 * ({@link LordFight}), or a contract.
 */
public class ElementalLord extends ElementalEntity {
    /** How long a copy of it lasts. */
    private static final int COPY_TICKS = 300;
    private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);
    /** Who it offers a contract to, and until when; whether its offer was turned down (it makes only one). */
    private @Nullable UUID offeredTo;
    private long offerUntil;
    private boolean refused;
    /** The worthy player whose blow is landing now. */
    private @Nullable ServerPlayer striker;
    private final LordFight fight = new LordFight(this);
    /** A lord of darkness's copy: gone at the first blow or after a while, leaves nothing, and is never saved. */
    private boolean copy;

    public ElementalLord(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 400;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return ElementalEntity.attributes().add(Attributes.MAX_HEALTH, 600).add(Attributes.ATTACK_DAMAGE, 18)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 12);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void become(Affinity affinity, int stage) {
        super.become(affinity, 4);
        strong();
        setHealth(getMaxHealth());
        bar.setName(getDisplayName());
    }

    /** As strong as the settings say; one from an older world keeps its share of health. */
    private void strong() {
        float share = getHealth() / getMaxHealth();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(RacesConfig.LORD_HEALTH.get());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(RacesConfig.LORD_ATTACK.get());
        setHealth(share * getMaxHealth());
    }

    /** Struck down to the last of its strength by someone worthy, it makes its offer ({@link Contracts}) instead of falling. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide()) return super.hurt(source, amount);
        if (copy) {
            vanish();
            return true;
        }
        if (offeredTo != null) {
            if (!(source.getEntity() instanceof Player) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;   // a follower's blow is no answer
            if (ContractTerms.stillSwinging(level().getGameTime(), offerUntil, RacesConfig.CONTRACT_WAIT.get())) return false;
            refuse();                                                                         // struck in answer: it fights to the end
        }
        if (!refused && offeredTo == null && source.getEntity() instanceof ServerPlayer p && Contracts.worthy(p, affinity())) striker = p;
        try {
            return super.hurt(source, amount);
        } finally {
            striker = null;
        }
    }

    @Override
    public void setHealth(float health) {
        ServerPlayer worthy = striker;
        if (worthy != null) {
            float floor = ContractTerms.floor(getMaxHealth(), RacesConfig.CONTRACT_AT.get());
            if (health < floor) {
                striker = null;
                health = floor;
                offer(worthy);
            }
        }
        super.setHealth(health);
    }

    private void offer(ServerPlayer player) {
        fight.stop();
        offeredTo = player.getUUID();
        offerUntil = level().getGameTime() + RacesConfig.CONTRACT_WAIT.get() * 20L;
        setTarget(null);
        getNavigation().stop();
        // those it called on lower theirs too
        for (ElementalEntity e : level().getEntitiesOfClass(ElementalEntity.class, getBoundingBox().inflate(48), e -> e != this && e.affinity() == affinity() && e.getTarget() == player)) e.calm();
        player.sendSystemMessage(Component.translatable("message.tensura_anotherworld.contract.offer", getDisplayName(),
                new ItemStack(core(affinity())).getHoverName(), RacesConfig.CONTRACT_WAIT.get()).withStyle(ChatFormatting.GOLD));
        playSound(SoundEvents.BELL_RESONATE, 2.0F, 0.7F);
    }

    private void refuse() {
        offeredTo = null;
        refused = true;
    }

    /** Copies of itself appear around its target, and it takes the place of one. */
    void split(ServerLevel level, LivingEntity target) {
        int real = random.nextInt(4);
        double turn = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 4; i++) {
            double x = target.getX() + Math.cos(turn + i * Math.PI / 2) * 5, y = target.getY() + 0.5, z = target.getZ() + Math.sin(turn + i * Math.PI / 2) * 5;
            level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.5, z, 20, 0.4, 0.8, 0.4, 0.02);
            if (i == real) {
                if (level.noCollision(this, getBoundingBox().move(x - getX(), y - getY(), z - getZ()))) teleportTo(x, y, z);
                continue;
            }
            ElementalLord other = RacesEntities.ELEMENTAL_LORD.get().create(level);
            if (other == null) continue;
            other.become(affinity(), 4);
            other.copy = true;
            other.xpReward = 0;
            other.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(RacesConfig.LORD_ATTACK.get() / 3);
            other.getAttribute(TensuraAttributes.MAX_MAGICULE).setBaseValue(100);
            other.getAttribute(TensuraAttributes.MAX_AURA).setBaseValue(100);
            other.moveTo(x, y, z, getYRot(), 0);
            if (!level.noCollision(other)) continue;
            level.addFreshEntity(other);
            other.setTarget(target);
        }
    }

    private void vanish() {
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 30, 0.4, 0.8, 0.4, 0.03);
        discard();
    }

    @Override
    public boolean shouldBeSaved() {
        return !copy && super.shouldBeSaved();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return !fight.stands() && super.doHurtTarget(target);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return offeredTo == null && super.canAttack(target);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(core(affinity()))) return super.mobInteract(player, hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResult.CONSUME;
        if (!p.getUUID().equals(offeredTo) || !Contracts.worthy(p, affinity())) return InteractionResult.PASS;
        held.consume(1, p);
        ((ServerLevel) level()).sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.8, getZ(), 120, 0.6, 1.2, 0.6, 0.15);
        Contracts.form(p, affinity());
        discard();                                                                            // its altar rests as if it had fallen
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName() {
        if (hasCustomName()) return super.getName();
        return Component.translatable("entity.tensura_anotherworld.elemental_lord.of", Component.translatable("element.tensura_anotherworld." + affinity().getSerializedName()));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (copy) {
            if (tickCount > COPY_TICKS) vanish();
            return;
        }
        if (tickCount == 1) strong();
        bar.setProgress(getHealth() / getMaxHealth());
        if (offeredTo != null) {
            setTarget(null);
            if (tickCount % 10 == 0 && level() instanceof ServerLevel level)
                level.sendParticles(ParticleTypes.ENCHANT, getX(), getY() + 2.5, getZ(), 20, 0.8, 1, 0.8, 0.5);
            if (level().getGameTime() >= offerUntil) {
                if (level().getPlayerByUUID(offeredTo) instanceof ServerPlayer p)
                    p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.contract.lapsed", getDisplayName()));
                refuse();
            }
        } else if (level() instanceof ServerLevel level) {
            fight.tick(level);
        }
        if (tickCount % 100 == 0 && level() instanceof ServerLevel level) LordRecords.of(level.getServer()).seen(this);
    }

    /** Its altar is told that it is gone for good, or where to look for it. */
    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!(level() instanceof ServerLevel level) || getRemovalReason() == null) return;
        LordRecords records = LordRecords.of(level.getServer());
        if (getRemovalReason().shouldDestroy()) records.fallen(getUUID());
        else records.seen(this);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (copy) return;
        bar.setName(getDisplayName());
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public float getScale() {
        return 1.0F;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", fight.phase());
        tag.putBoolean("Refused", refused || offeredTo != null);                              // an offer doesn't outlast the lord being unloaded
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        refused = tag.getBoolean("Refused");
        fight.load(tag.getInt("Phase"));
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        spawnAtLocation(new ItemStack(RacesItems.ELEMENTAL_LORD_CORE.get()));
        spawnAtLocation(new ItemStack(RacesItems.SPIRIT_STONE.get(), 6 + random.nextInt(6)));
        spawnAtLocation(new ItemStack(item("tensura:elemental_essence"), 8 + random.nextInt(8)));
        spawnAtLocation(new ItemStack(core(affinity())));
    }

    /** The element core of an element: Tensura's for the five it has, ours for light and darkness. */
    public static Item core(Affinity affinity) {
        return switch (affinity) {
            case FLAME -> item("tensura:element_core_fire");
            case WATER -> item("tensura:element_core_water");
            case WIND -> item("tensura:element_core_wind");
            case EARTH -> item("tensura:element_core_earth");
            case SPACE -> item("tensura:element_core_space");
            case LIGHT -> RacesItems.ELEMENT_CORE_LIGHT.get();
            case DARKNESS -> RacesItems.ELEMENT_CORE_DARKNESS.get();
        };
    }
}
