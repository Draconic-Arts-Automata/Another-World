package nz.co.draconicartsautomata.tensura_anotherworld.nation.tensura;

import io.github.manasmods.tensura.entity.template.subclass.IOtherworlder;
import io.github.manasmods.tensura.entity.template.subclass.ISubordinate;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.nations.api.Citizenship;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.TamableAnimal;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The nations framework's {@link Citizenship} in Tensura's terms: Tensura naming makes members, EP is strength,
 * subordinates (named, tamed) are owned, and the subordinates' wander order sends workers to work. Every call the
 * nation makes into Tensura goes through here, so an API change in Tensura touches one file.
 */
public final class TensuraBridge implements Citizenship {

    /** The name Tensura's naming gave this creature, or null if it has none. */
    @Override
    public @Nullable String name(LivingEntity entity) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        return existence == null ? null : existence.getName();
    }

    /** The creature's maximum EP (Tensura's measure of power). */
    @Override
    public double strength(LivingEntity entity) {
        return EnergyHelper.getMaxEP(entity);
    }

    /** Gives a creature a Tensura name (rival nations' people). */
    @Override
    public void setName(LivingEntity entity, String name) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence == null) return;
        existence.setName(name);
        existence.markDirty();
    }

    /** Whether {@code owner} named this creature (permanent owner) or owns it as a subordinate / tamed pet. */
    @Override
    public boolean isOwnedBy(LivingEntity entity, UUID owner) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence != null && owner.equals(existence.getPermanentOwner())) return true;
        if (entity instanceof ISubordinate sub && owner.equals(sub.getOwnerUUID())) return true;
        return entity instanceof TamableAnimal tamable && owner.equals(tamable.getOwnerUUID());
    }

    /**
     * Makes a creature the leader's ally: owned (a tamed subordinate, so it takes owner commands), no longer hostile
     * to the leader (Tensura's neutral list, target and anger cleared), tagged as an ally. False if it can't be owned.
     */
    @Override
    public boolean makeAlly(LivingEntity entity, UUID leader) {
        if (!(entity instanceof TamableAnimal tamable)) return false;
        tamable.setOwnerUUID(leader);
        tamable.setTame(true, true);
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence != null) {
            existence.addNeutralTarget(leader);
            existence.markDirty();
        }
        if (entity instanceof Mob mob) {
            mob.setTarget(null);
            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            mob.setPersistenceRequired();
        }
        if (entity instanceof NeutralMob neutral) neutral.stopBeingAngry();
        entity.addTag(ALLY_TAG);
        return true;
    }

    /** One of the story's otherworlders (Shizu, Kirara, Kyoya...): they come with their own names. */
    @Override
    public boolean storyCharacter(LivingEntity entity) {
        return entity instanceof IOtherworlder;
    }

    /** A True Demon Lord or True Hero (Tensura's awakenings). */
    @Override
    public boolean awakened(LivingEntity entity) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        return existence != null && (existence.isTrueDemonLord() || existence.isTrueHero());
    }

    /** Whether {@code leader} gave the creature its name (Tensura's permanent owner). */
    @Override
    public boolean namedBy(LivingEntity entity, UUID leader) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        return existence != null && leader.equals(existence.getPermanentOwner());
    }

    /** Someone else already owns it (named it, or keeps it as a subordinate / pet). */
    @Override
    public boolean ownedByAnother(LivingEntity entity, UUID leader) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        UUID named = existence == null ? null : existence.getPermanentOwner();
        if (named != null && !named.equals(leader)) return true;
        return entity instanceof TamableAnimal t && t.getOwnerUUID() != null && !t.getOwnerUUID().equals(leader);
    }

    /** Makes the creature leave everyone in {@code ids} alone (guests at the tavern). */
    @Override
    public void befriend(LivingEntity entity, Iterable<UUID> ids) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence == null) return;
        for (UUID id : ids) existence.addNeutralTarget(id);
        existence.markDirty();
    }

    /** A Tensura subordinate's owner command is "wander" (the mode the nation uses for its workers). */
    @Override
    public boolean isWandering(LivingEntity entity) {
        return entity instanceof ISubordinate t && t.isWandering() && !t.isOrderedToSit();
    }

    /** Puts a subordinate to wander around {@code pos}; false if it isn't a Tensura subordinate. */
    @Override
    public boolean wanderAround(LivingEntity entity, BlockPos pos) {
        if (!(entity instanceof ISubordinate t)) return false;
        t.setOrderedToSit(false);
        t.setWandering(true);
        t.setWanderPos(pos);
        return true;
    }

    /** Moves the wander centre without changing the owner command. */
    @Override
    public void setWanderPos(LivingEntity entity, BlockPos pos) {
        if (entity instanceof ISubordinate t && !t.getWanderPos().equals(pos)) t.setWanderPos(pos);
    }

    /** Spends {@code amount} of its magicules; false (and nothing spent) if it doesn't have them. */
    public static boolean spend(LivingEntity entity, double amount) {
        if (amount <= 0) return true;
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence == null || existence.getMagicule() < amount) return false;
        existence.setMagicule(existence.getMagicule() - amount);
        existence.markDirty();
        return true;
    }

    /** The spirit whole again (a match's fighters, before and after); a soul worn out kills. */
    public static void wholeSpirit(LivingEntity entity) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence == null || !entity.getAttributes().hasAttribute(TensuraAttributes.MAX_SPIRITUAL_HEALTH)) return;
        existence.setSpiritualHealth(entity.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH));
        existence.markDirty();
    }

    /** Somebody made for one match: this much EP, which nobody gains by felling them. */
    public static void energy(LivingEntity entity, double ep) {
        EnergyHelper.setBaseMaxEP(entity, ep);
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence != null) existence.setSkippingEPDrop(true);
    }

    /** Back from the dead: body and spirit whole again, half its magicules and aura; a killer gains no more EP by it. */
    public static void restored(LivingEntity entity) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence == null) return;
        existence.setMagicule(entity.getAttributeValue(TensuraAttributes.MAX_MAGICULE) / 2);
        existence.setAura(entity.getAttributeValue(TensuraAttributes.MAX_AURA) / 2);
        existence.setSpiritualHealth(entity.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH));
        existence.setSkippingEPDrop(true);
        existence.markDirty();
    }
}
