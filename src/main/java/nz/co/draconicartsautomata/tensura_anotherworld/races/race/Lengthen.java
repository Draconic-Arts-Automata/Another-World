package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import io.github.manasmods.manascore.race.api.ManasRace;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Our stages and branches put into Tensura's own lines (which have no hook for it - a mixin on the race instance asks
 * here): a Tensura race gains our races as next evolutions (and loses the one an in-between stage now stands in front
 * of), and a Tensura race our line leads into lists ours among its previous ones. Worked out once from the specs.
 */
public final class Lengthen {
    private static Map<ResourceLocation, Patch> next, previous;

    private record Patch(Set<ResourceLocation> add, Set<ResourceLocation> remove) {
        Patch() {
            this(new LinkedHashSet<>(), new LinkedHashSet<>());
        }
    }

    private Lengthen() {
    }

    private static synchronized void build() {
        if (next != null) return;
        Map<ResourceLocation, Patch> n = new HashMap<>(), p = new HashMap<>();
        for (Spec s : RaceLines.SPECS.values()) {
            ResourceLocation self = ResourceLocation.parse(s.id());
            for (String f : s.from()) {
                if (RaceLines.SPECS.containsKey(f)) continue;
                Patch patch = n.computeIfAbsent(ResourceLocation.parse(f), k -> new Patch());
                patch.add.add(self);
                for (String b : s.before()) patch.remove.add(ResourceLocation.parse(b));
            }
            for (String t : s.next()) {
                if (RaceLines.SPECS.containsKey(t)) continue;
                Patch patch = p.computeIfAbsent(ResourceLocation.parse(t), k -> new Patch());
                patch.add.add(self);
                if (s.before().contains(t)) for (String f : s.from()) patch.remove.add(ResourceLocation.parse(f));
            }
        }
        previous = p;
        next = n;
    }

    public static List<ManasRace> next(ResourceLocation race, List<ManasRace> evolutions) {
        build();
        return apply(next.get(race), evolutions);
    }

    public static List<ManasRace> previous(ResourceLocation race, List<ManasRace> evolutions) {
        build();
        return apply(previous.get(race), evolutions);
    }

    /** A Tensura race's default evolution, moved to our stage when that stage now stands in front of it. */
    @Nullable
    public static ManasRace defaultEvolution(ResourceLocation race, @Nullable ManasRace evolution) {
        build();
        Patch patch = next.get(race);
        if (patch == null || evolution == null || !patch.remove.contains(evolution.getRegistryName())) return evolution;
        List<ManasRace> ours = LineRace.resolve(patch.add.stream().map(ResourceLocation::toString).toList());
        return ours.isEmpty() ? evolution : ours.getFirst();
    }

    private static List<ManasRace> apply(@Nullable Patch patch, List<ManasRace> evolutions) {
        if (patch == null) return evolutions;
        List<ManasRace> out = new ArrayList<>(evolutions.size() + patch.add.size());
        for (ManasRace r : evolutions) if (!patch.remove.contains(r.getRegistryName())) out.add(r);
        for (ManasRace r : LineRace.resolve(patch.add.stream().map(ResourceLocation::toString).toList())) if (!out.contains(r)) out.add(r);
        return out;
    }
}
