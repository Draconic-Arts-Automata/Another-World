package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.SubordinateHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Holders;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Necronomicon raises the fallen: creatures that died near the owner in the last two minutes stand up again and fight for it a while, then
 * fall to dust. Not players, not anyone's followers, no townsfolk, no bosses, nobody stronger than the owner. The raised leave
 * nothing behind, and are never saved with the world.
 */
public final class Fallen {
    private static final String RAISED = "tensura_anotherworld:raised";
    private static final int KEPT = 12, WITHIN = 2400;

    private Fallen() {
    }

    private record Body(EntityType<?> type, CompoundTag data, double power, long at, Level level) {
    }

    /** Marks who the fallen within {@code range} are kept for, while its ultimate is on. */
    public static final class Mourner implements Passive {
        private static final Map<LivingEntity, Deque<Body>> DEAD = new WeakHashMap<>();
        private final double range;

        public Mourner(double range) {
            this.range = range;
        }
    }

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob dead) || !(dead.level() instanceof ServerLevel level) || dead instanceof Npc || raised(dead)) return;
        if (dead.getType().is(Tags.EntityTypes.BOSSES) || !dead.getType().canSerialize() || SubordinateHelper.getSubordinateOwnerUUID(dead) != null) return;
        for (Holders.Active<Mourner> a : Holders.active(Mourner.class)) {
            if (a.owner() == dead || a.owner().level() != level || a.owner().distanceTo(dead) > a.passive().range) continue;
            Deque<Body> bodies = Mourner.DEAD.computeIfAbsent(a.owner(), o -> new ArrayDeque<>());
            bodies.addLast(new Body(dead.getType(), dead.saveWithoutId(new CompoundTag()), EnergyHelper.getMaxEP(dead), level.getGameTime(), level));
            if (bodies.size() > KEPT) bodies.removeFirst();
        }
    }

    private static boolean raised(Entity e) {
        return e.getPersistentData().contains(RAISED);
    }

    public static void onDrops(LivingDropsEvent event) {
        if (raised(event.getEntity())) event.setCanceled(true);
    }

    public static void onExperience(LivingExperienceDropEvent event) {
        if (raised(event.getEntity())) event.setCanceled(true);
    }

    /** They stay what they were: a zombie turned to a drowned, or a slime come apart, would be somebody new, who stays and leaves things. */
    public static void onConversion(LivingConversionEvent.Pre event) {
        if (raised(event.getEntity())) event.setCanceled(true);
    }

    public static void onSplit(MobSplitEvent event) {
        if (raised(event.getParent())) event.setCanceled(true);
    }

    /** One that was saved with the world after all (the server stopped while it stood) is dust. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && raised(event.getEntity())) event.setCanceled(true);
    }

    /** Raises up to {@code most} of them, the latest first, for {@code seconds}, with {@code share} of their health. */
    public static Ability raise(double magicules, int cooldown, int most, int seconds, float share) {
        return new Strikes.Simple("raise_fallen", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            Deque<Body> bodies = Mourner.DEAD.getOrDefault(u, new ArrayDeque<>());
            long now = u.level().getGameTime();
            double mine = EnergyHelper.getMaxEP(u);
            bodies.removeIf(b -> now - b.at() > WITHIN || b.level() != u.level());
            List<Mob> risen = new ArrayList<>();
            for (Iterator<Body> it = bodies.descendingIterator(); it.hasNext() && risen.size() < most; ) {
                Body b = it.next();
                if (b.power() > mine) continue;
                Mob e = stand(use, b, share, seconds);
                it.remove();
                if (e != null) risen.add(e);
            }
            if (risen.isEmpty()) {
                use.fail("tensura_anotherworld.fallen.none");
                return false;
            }
            Ongoing.start(use, "fallen", seconds * 20, age -> {
                if (age % 10 == 0) for (Mob e : risen) if (e.isAlive()) use.level().sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 0.3, e.getZ(), 2, 0.3, 0.2, 0.3, 0.01);
                return risen.stream().anyMatch(Mob::isAlive);
            }, () -> {
                for (Mob e : risen) {
                    if (e.isRemoved()) continue;
                    if (e.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.ASH, e.getX(), e.getY() + 0.8, e.getZ(), 40, 0.4, 0.6, 0.4, 0.02);
                    e.discard();
                }
            });
            use.tell("tensura_anotherworld.fallen.raised", risen.size());
            use.cast();
            return true;
        });
    }

    private static @Nullable Mob stand(Use use, Body b, float share, int seconds) {
        if (!(b.type().create(use.level()) instanceof Mob e)) return null;
        CompoundTag data = b.data().copy();
        for (String gone : List.of("UUID", "Health", "DeathTime", "HurtTime", "Passengers", "leash", "Fire", "active_effects", "FallDistance",
                "Items", "Inventory", "SaddleItem", "body_armor_item")) data.remove(gone);
        e.load(data);
        e.setUUID(UUID.randomUUID());
        e.setHealth(Math.max(1, e.getMaxHealth() * share));
        e.setTarget(null);
        e.setCanPickUpLoot(false);                                             // it would go to dust with them
        e.getPersistentData().putBoolean(RAISED, true);
        IExistence existence = TensuraStorages.getExistenceFrom(e);
        if (existence != null) {                                                 // who slays them again gains nothing by it
            existence.setSkippingEPDrop(true);
            existence.markDirty();
        }
        if (!use.level().addFreshEntity(e)) return null;
        if (!Dominion.dominate(use, e, seconds * 20)) {
            e.discard();
            return null;
        }
        use.level().sendParticles(ParticleTypes.SCULK_SOUL, e.getX(), e.getY() + 0.5, e.getZ(), 15, 0.3, 0.6, 0.3, 0.03);
        return e;
    }
}
