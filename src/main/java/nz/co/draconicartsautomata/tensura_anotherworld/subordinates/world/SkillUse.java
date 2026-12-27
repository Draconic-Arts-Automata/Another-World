package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.SubordinatesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Subordinates use their skills in a fight on their own: what sits in the slots of their active preset (the Skills
 * tab sets them; Thought Communication switches the preset). A use is the player's own path - the ability key pressed
 * through Tensura (activation, cost, cooldown), held a moment, let go - aimed at the foe: the creature it targets, or
 * the one that just hurt it. One slot after another, one use per interval.
 */
public final class SkillUse {
    /** A key held down: whose, which slot (its key number), when to let go. */
    private record Held(Mob user, LivingEntity foe, TensuraBridge.Slot slot, int key, long releaseAt) {
    }

    private static final Map<UUID, Held> HELD = new ConcurrentHashMap<>();
    /** How long after being hurt the attacker still counts as the foe (ticks). */
    private static final int HURT_MEMORY = 100;

    private SkillUse() {
    }

    /** Who it fights now, if anyone: its target, else whoever hurt it lately - never an ally. */
    static @Nullable LivingEntity foe(Mob sub) {
        LivingEntity target = sub.getTarget();
        if (target != null && target.isAlive() && !TensuraBridge.allied(sub, target)) return target;
        LivingEntity hurtBy = sub.getLastHurtByMob();
        if (hurtBy != null && hurtBy.isAlive() && sub.tickCount - sub.getLastHurtByMobTimestamp() < HURT_MEMORY
                && !TensuraBridge.allied(sub, hurtBy)) return hurtBy;
        return null;
    }

    /** Once a second for each subordinate: in a fight and due, it presses the next ready skill of its active preset. */
    static void fight(Mob sub) {
        if (!SubordinatesConfig.USE_SKILLS.get() || HELD.containsKey(sub.getUUID()) || sub.getServer() == null) return;
        Tally tally = sub.getData(Subordinates.TALLY);
        long now = sub.getServer().getTickCount();
        if (now < tally.nextUse) return;
        LivingEntity foe = foe(sub);
        if (foe == null || foe.level() != sub.level() || sub.distanceTo(foe) > SubordinatesConfig.USE_RANGE.get() || !sub.hasLineOfSight(foe)) return;
        List<TensuraBridge.Slot> slots = TensuraBridge.slots(sub, TensuraBridge.activePreset(sub));
        for (int k = 0; k < slots.size(); k++) {
            int i = Math.floorMod(tally.turn + k, slots.size());
            TensuraBridge.Slot slot = slots.get(i);
            if (slot.empty() || !TensuraBridge.ready(sub, slot)) continue;
            aim(sub, foe);
            if (!TensuraBridge.press(sub, slot, i)) continue;
            HELD.put(sub.getUUID(), new Held(sub, foe, slot, i, now + SubordinatesConfig.HOLD_TICKS.get()));
            tally.turn = i + 1;
            tally.lastUsed = slot.skill();
            tally.nextUse = now + SubordinatesConfig.USE_INTERVAL.get();
            return;
        }
    }

    private static void aim(Mob sub, LivingEntity foe) {
        sub.lookAt(EntityAnchorArgument.Anchor.EYES, foe.getEyePosition());
        sub.setYHeadRot(sub.getYRot());
    }

    /** Keeps each held key aimed and lets it go when its time is up (or its holder is gone). */
    public static void onServerTick(ServerTickEvent.Post event) {
        if (HELD.isEmpty()) return;
        long now = event.getServer().getTickCount();
        for (Map.Entry<UUID, Held> e : HELD.entrySet()) {
            Held h = e.getValue();
            if (h.user().isRemoved() || !h.user().isAlive()) {
                HELD.remove(e.getKey());
                continue;
            }
            if (h.foe().isAlive() && h.foe().level() == h.user().level()) aim(h.user(), h.foe());
            if (now < h.releaseAt()) continue;
            TensuraBridge.release(h.user(), h.slot(), h.key());
            HELD.remove(e.getKey());
        }
    }
}
