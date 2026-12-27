package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import nz.co.draconicartsautomata.nations.match.Matches;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Unlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.SubordinatesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Stat;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.SubordinatePayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Tallies what subordinates do ({@link Stat}) as it happens, and runs each subordinate's once-a-second round: its
 * movement, the roster, a waiting preset order, growth and Food Chain, its duty ({@link Duties}), its skills in a fight, its appetite ({@link Appetite}:
 * it feeds itself). Also the way in: a sneak-right-click opens its screen.
 */
public final class Tracking {
    /** Moves longer than this in one second are teleports, not swimming or flight. */
    private static final double MAX_STEP = 40;

    private Tracking() {
    }

    /** Its master, if it's a subordinate. */
    public static @Nullable UUID owner(LivingEntity entity) {
        return entity.level().isClientSide ? null : TensuraBridge.owner(entity);
    }

    private static @Nullable ServerPlayer online(LivingEntity sub, UUID owner) {
        MinecraftServer server = sub.getServer();
        return server == null ? null : server.getPlayerList().getPlayer(owner);
    }

    // ---- the once-a-second round -----------------------------------------------------------------

    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob sub) || sub.level().isClientSide || !sub.isAlive()) return;
        if ((sub.tickCount + sub.getId()) % 20 != 0) return;              // each one once a second, spread over the ticks
        UUID owner = owner(sub);
        if (owner == null) return;
        Tally tally = sub.getData(Subordinates.TALLY);
        double moved = tally.moved(sub.position());
        if (moved > 0 && moved < MAX_STEP && !sub.isPassenger()) {
            if (sub.isInWater()) tally.add(Stat.BLOCKS_SWUM, moved);
            else if (!sub.onGround() && !sub.onClimbable()) tally.add(Stat.BLOCKS_FLOWN, moved);
        }
        Roster roster = Roster.of(sub.getServer());
        Roster.Entry seen = roster.seen(sub, owner);
        if (seen.pending() >= 0) {                                         // a Thought Communication order left while away
            Orders.switchTo(sub, seen.pendingName(), seen.pending());
            roster.done(sub.getUUID());
        }
        if (sub.tickCount % SubordinatesConfig.CHECK_INTERVAL.get() < 20) {
            Growth.check(sub, online(sub, owner));
            if (SubordinatesConfig.ULTIMATES.get()) Unlocks.check(sub, Unlocks.Occasion.GROWTH);
        }
        boolean match = Matches.fighting(sub);                             // in the ring no post calls it away, and no meal heals it
        if (!match) Duties.tick(sub, owner);
        SkillUse.fight(sub);
        if (!match) Appetite.tick(sub, owner);
    }

    // ---- kills ---------------------------------------------------------------------------------

    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide || dead.getServer() == null) return;
        if (owner(dead) != null) Roster.of(dead.getServer()).forget(dead.getUUID());
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof LivingEntity killer)) return;
        if (TensuraBridge.undead(dead)) undeadSlain(dead, killer);
        if (owner(killer) == null) return;
        Tally t = killer.getData(Subordinates.TALLY);
        t.add(Stat.KILLS, 1);
        if (killer.level().isNight()) t.add(Stat.NIGHT_KILLS, 1);
        if (killer.level().getMaxLocalRawBrightness(killer.blockPosition()) <= 7) t.add(Stat.DARK_KILLS, 1);
        if (killer.isInWater() || dead.isInWater()) t.add(Stat.WATER_KILLS, 1);
        if (!killer.onGround() && !killer.isInWater() && !killer.isPassenger()) t.add(Stat.AIRBORNE_KILLS, 1);
        if (source.is(Subordinates.FIRE) || dead.isOnFire()) t.add(Stat.FIRE_KILLS, 1);
        if (source.getDirectEntity() == killer && killer.getMainHandItem().is(ItemTags.SWORDS)) t.add(Stat.SWORD_KILLS, 1);
        if (source.getDirectEntity() instanceof AbstractArrow) t.add(Stat.BOW_KILLS, 1);
        if (TensuraBridge.ep(dead) < TensuraBridge.ep(killer) / 2) t.add(Stat.WEAKER_KILLS, 1);
        if (dead.getType().is(Subordinates.MAGIC_USERS) || TensuraBridge.usesMagic(dead)) t.add(Stat.MAGIC_USERS_KILLED, 1);
        if (dead.getType().is(Subordinates.SLIMES)) t.add(Stat.SLIMES_KILLED, 1);
        if (dead.getType().is(Subordinates.SPIDERS)) t.add(Stat.SPIDERS_KILLED, 1);
        if (dead.getType().is(Subordinates.INSECTS)) t.add(Stat.INSECTS_KILLED, 1);
        if (dead.getType().is(Subordinates.CENTIPEDES)) t.add(Stat.CENTIPEDES_KILLED, 1);
        if (dead.getType().is(Subordinates.ORC_LORDS)) t.add(Stat.ORC_LORDS_KILLED, 1);
        if (dead.getType().is(Subordinates.CHARYBDIS)) t.add(Stat.CHARYBDIS, 1);
        String skill = TensuraBridge.abilitySkill(source);
        if (source.is(Subordinates.EATING) || skill != null && SubordinatesConfig.EATING_SKILLS.get().contains(skill)) t.add(Stat.MOBS_EATEN, 1);
    }

    /** An undead slain by a master or one of its subordinates counts for that master's other subordinates near it. */
    private static void undeadSlain(LivingEntity dead, LivingEntity killer) {
        UUID side = killer instanceof Player ? killer.getUUID() : owner(killer);
        if (side == null) return;
        int near = SubordinatesConfig.NEAR.get();
        for (Mob sub : dead.level().getEntitiesOfClass(Mob.class, dead.getBoundingBox().inflate(near))) {
            if (sub != killer && sub.isAlive() && side.equals(owner(sub))) sub.getData(Subordinates.TALLY).add(Stat.UNDEAD_SLAIN_NEARBY, 1);
        }
    }

    // ---- damage --------------------------------------------------------------------------------

    public static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity hurt = event.getEntity();
        if (hurt.level().isClientSide) return;
        float amount = event.getNewDamage();
        if (amount <= 0) return;
        DamageSource source = event.getSource();
        if (owner(hurt) != null) {
            Tally t = hurt.getData(Subordinates.TALLY);
            t.add(Stat.DAMAGE_TAKEN, amount);
            if (source.is(DamageTypeTags.IS_PROJECTILE)) t.add(Stat.PROJECTILE_DAMAGE_TAKEN, amount);
            if (hurt.isAlive() && hurt.getHealth() < hurt.getMaxHealth() / 4) t.add(Stat.NEAR_DEATH, 1);
        }
        if (source.getEntity() instanceof LivingEntity attacker && source.is(Subordinates.DRAINING) && owner(attacker) != null) {
            attacker.getData(Subordinates.TALLY).add(Stat.HEALTH_DRAINED, amount);
        }
    }

    // ---- magic ---------------------------------------------------------------------------------

    public static void onMagicCast(LivingEntity caster) {
        if (owner(caster) != null) caster.getData(Subordinates.TALLY).add(Stat.SPELLS_CAST, 1);
    }

    // ---- work ----------------------------------------------------------------------------------

    /**
     * A subordinate did work the tally counts (the nation's miners, foresters, crafters, smelters): {@code stat} by
     * {@code amount}; crafting and smelting near its master also count as made near the master.
     */
    public static void worked(LivingEntity sub, Stat stat, double amount) {
        UUID owner = owner(sub);
        if (owner == null) return;
        Tally t = sub.getData(Subordinates.TALLY);
        t.add(stat, amount);
        if (stat == Stat.BLOCKS_MINED) t.add(Stat.BLOCKS_BROKEN, amount);
        if (stat == Stat.ITEMS_CRAFTED || stat == Stat.ITEMS_SMELTED) {
            ServerPlayer master = online(sub, owner);
            if (master != null && master.level() == sub.level() && master.distanceTo(sub) <= SubordinatesConfig.NEAR.get()) {
                t.add(Stat.CRAFTED_NEAR_MASTER, amount);
            }
        }
    }

    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        madeByMaster(event.getEntity(), event.getCrafting().getCount(), Stat.ITEMS_CRAFTED);
    }

    public static void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        madeByMaster(event.getEntity(), event.getSmelting().getCount(), Stat.ITEMS_SMELTED);
    }

    /** The master made something: it counts for each of its subordinates near it. */
    private static void madeByMaster(Player master, int count, Stat stat) {
        if (master.level().isClientSide || count <= 0) return;
        int near = SubordinatesConfig.NEAR.get();
        for (Mob sub : master.level().getEntitiesOfClass(Mob.class, master.getBoundingBox().inflate(near))) {
            if (!master.getUUID().equals(owner(sub))) continue;
            Tally t = sub.getData(Subordinates.TALLY);
            t.add(stat, count);
            t.add(Stat.CRAFTED_NEAR_MASTER, count);
        }
    }

    // ---- the master's right-click ----------------------------------------------------------------

    /** Sneak-right-click on one's own subordinate: its screen (a plain right-click is Tensura's own). */
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof Mob sub) || !sub.isAlive()) return;
        if (!player.isShiftKeyDown() || !player.getUUID().equals(owner(sub))) return;
        SubordinatePayloads.open(player, sub);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
