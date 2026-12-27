package nz.co.draconicartsautomata.tensura_anotherworld.quests.core;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Which steps of the nation quests a nation has reached, from what it is right now (plain values, so it is tested
 * without a game). Each step is a quiet advancement {@code tensura_anotherworld:nation/<step>}; once given it stays,
 * so a step only has to be true at one look.
 */
public final class TownSteps {
    /** Citizen counts with a step of their own (the wall's tiers: palisade, cobblestone, stone bricks). */
    public static final int[] CITIZENS = {10, 40, 100};

    /** What a finished building gives (its data's {@code provides}, or {@code job:<id>}) -> the step it is. */
    private static final Map<String, String> BUILDINGS = Map.ofEntries(
            Map.entry("inn", "tavern"), Map.entry("school", "school"), Map.entry("clinic", "clinic"),
            Map.entry("library", "library"), Map.entry("graveyard", "graveyard"), Map.entry("job:cook", "kitchen"),
            Map.entry("job:waiter", "restaurant"), Map.entry("job:explorer", "lodge"), Map.entry("job:smith", "smithy"),
            Map.entry("wall_feature", "gate"));

    private TownSteps() {
    }

    /**
     * @param citizens     citizens on its rolls
     * @param jobs         ids of the jobs its citizens hold
     * @param zones        ids of the zone types painted
     * @param gives        what its finished buildings give, {@code job:<id>} for the job each employs, {@code wall_feature}
     *                     for a tower or gatehouse and {@code any} for a building of any kind
     * @param guests       travellers at the inn
     * @param child        whether a child lives there
     * @param expeditions  expeditions its explorers have come home from
     * @param wall         whether it has a wall
     * @param roads        whether its people have worn a way deep enough to be paved
     * @param rivalNear    whether the leader stands before a rival's seat
     * @param stances      ids of the relations it has with rivals ({@code peace}, {@code alliance}, {@code war}, {@code vassal})
     * @param traded       whether it has traded with a rival
     * @param conquered    whether it holds a rival's land
     */
    public record Town(int citizens, Set<String> jobs, Set<String> zones, Set<String> gives, int guests, boolean child,
                       int expeditions, boolean wall, boolean roads, boolean rivalNear, Set<String> stances,
                       boolean traded, boolean conquered) {
    }

    public static Set<String> reached(Town t) {
        Set<String> out = new LinkedHashSet<>();
        out.add("founded");
        for (int n : CITIZENS) if (t.citizens() >= n) out.add("citizens_" + n);
        if (t.jobs().contains("farmer") && t.zones().contains("farm") && t.zones().contains("storage")) out.add("farm");
        if (t.jobs().contains("miner") || t.jobs().contains("quarrier") || t.jobs().contains("forester")) out.add("gather");
        if (t.jobs().contains("guard")) out.add("guard");
        if (t.gives().contains("any")) out.add("built");
        BUILDINGS.forEach((gives, step) -> {
            if (t.gives().contains(gives)) out.add(step);
        });
        if (t.guests() > 0) out.add("guest");
        if (t.child()) out.add("child");
        if (t.expeditions() > 0) out.add("expedition");
        if (t.wall()) out.add("wall");
        if (t.roads()) out.add("road");
        if (t.rivalNear()) out.add("rival");
        if (t.traded()) out.add("trade");
        if (t.stances().contains("peace") || t.stances().contains("alliance")) out.add("peace");
        if (t.stances().contains("alliance")) out.add("alliance");
        if (t.stances().contains("vassal") || t.conquered()) out.add("victory");
        return out;
    }

    /** Every step there is (each needs its advancement file). */
    public static Set<String> all() {
        Set<String> out = new LinkedHashSet<>(Set.of("founded", "farm", "gather", "guard", "built", "guest", "child", "expedition",
                "wall", "road", "rival", "trade", "peace", "alliance", "victory"));
        for (int n : CITIZENS) out.add("citizens_" + n);
        out.addAll(BUILDINGS.values());
        return out;
    }
}
