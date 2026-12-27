package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import java.util.List;
import java.util.Optional;
import nz.co.draconicartsautomata.nations.people.world.Lives;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.people.People;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The people who appear for one summoning. */
final class Callers {
    private static final double AGE = 40;

    private Callers() {
    }

    /** @param robed whether they wear the caller's robe over their clothes */
    @Nullable
    static PersonEntity person(ServerLevel level, String race, BlockPos at, boolean robed) {
        PersonEntity p = Lives.spawn(level, race, Lives.anySex(), Vec3.atBottomCenterOf(at), AGE, null, null, null, Optional.empty(), 1);
        if (p != null) {
            Passing.mark(p);
            if (robed) {
                p.look(List.of(People.id("outfit/caller_robe").toString()));
            }
        }
        return p;
    }

    /** Who calls from a village or hamlet: one of the people who live there. In villages those are humans, as nations has it. */
    @Nullable
    static PersonEntity of(ServerLevel level, Places.Place place, BlockPos at) {
        String name = place.structure().getPath();
        return person(level, "tensura_anotherworld:" + (name.startsWith("hamlet_") ? name.substring("hamlet_".length()) : "human"), at, true);
    }

    static void health(Mob p, double health) {
        AttributeInstance i = p.getAttribute(Attributes.MAX_HEALTH);
        if (i != null) {
            i.setBaseValue(health);
            p.setHealth(p.getMaxHealth());
        }
    }
}
