package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.CreatureRace;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GrowthRules;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;

/**
 * A subordinate's race and race line. A creature with a Tensura race (people, otherworlders) has it; a monster without
 * one stands for the race its data names for its evolution stage (a named goblin's hobgoblin). The line is the Tensura
 * family the race is of (or evolved from): goblin, ogre, ... daemon, slime.
 */
public final class Lines {
    private Lines() {
    }

    /** Its race, if it has one or its kind stands for one. */
    public static Optional<ResourceLocation> race(LivingEntity entity) {
        Optional<ResourceLocation> own = TensuraBridge.race(entity);
        if (own.isPresent()) return own;
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        for (CreatureRace c : Subordinates.CREATURES.all().values()) {
            if (!c.entity().equals(type)) continue;
            return c.at(TensuraBridge.evolutionStage(entity)).map(ResourceLocation::tryParse).filter(TensuraBridge::raceExists);
        }
        return Optional.empty();
    }

    /** Its race line as the growth table names it, or null (no race, or a line the table doesn't have). */
    public static String line(LivingEntity entity) {
        return race(entity).flatMap(r -> TensuraBridge.family(entity, r)).map(f -> f.equals("demon") ? "daemon" : f)
                .filter(GrowthRules.LINES::contains).orElse(null);
    }

    /** Whether it has reached {@code race} or a later race of its line. */
    public static boolean reached(LivingEntity entity, String race) {
        return race(entity).map(r -> TensuraBridge.reached(entity, r, race)).orElse(false);
    }
}
