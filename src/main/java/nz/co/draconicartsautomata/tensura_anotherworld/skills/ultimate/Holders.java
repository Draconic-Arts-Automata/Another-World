package nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Creatures with an ultimate toggled on, ticked here (ManasCore only ticks skills every five seconds - too slow for
 * barriers and auras): passives every second, and every tick for the few that move the owner. A creature drops out
 * when nothing of it is toggled any more.
 */
public final class Holders {
    private static final Set<LivingEntity> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());

    private Holders() {
    }

    static void add(LivingEntity entity) {
        if (!entity.level().isClientSide) ACTIVE.add(entity);
    }

    /** A toggled-on passive of type {@code type}, its owner and the ultimate's instance. */
    public record Active<T>(LivingEntity owner, ManasSkillInstance instance, T passive) {
    }

    /** Every toggled-on passive of {@code type} (for effects that reach beyond their owner). */
    public static <T> List<Active<T>> active(Class<T> type) {
        List<Active<T>> out = new ArrayList<>();
        for (LivingEntity owner : List.copyOf(ACTIVE)) {
            if (owner.isRemoved() || !owner.isAlive()) continue;
            for (ManasSkillInstance instance : SkillAPI.getSkillsFrom(owner).getLearnedSkills()) {
                if (!(instance.getSkill() instanceof UltimateSkill ultimate) || !instance.isToggled()) continue;
                for (Object p : ultimate.def().passives()) if (type.isInstance(p)) out.add(new Active<>(owner, instance, type.cast(p)));
            }
        }
        return out;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) return;
        boolean second = event.getServer().getTickCount() % 20 == 0;
        for (LivingEntity entity : List.copyOf(ACTIVE)) {
            if (entity.isRemoved() || !entity.isAlive()) {
                ACTIVE.remove(entity);
                continue;
            }
            boolean any = false;
            for (ManasSkillInstance instance : new ArrayList<>(SkillAPI.getSkillsFrom(entity).getLearnedSkills())) {
                if (!(instance.getSkill() instanceof UltimateSkill ultimate) || !instance.isToggled()) continue;
                any = true;
                ultimate.tick(instance, entity);
                if (second && instance.isToggled()) ultimate.second(instance, entity);
            }
            if (!any) ACTIVE.remove(entity);
        }
    }
}
