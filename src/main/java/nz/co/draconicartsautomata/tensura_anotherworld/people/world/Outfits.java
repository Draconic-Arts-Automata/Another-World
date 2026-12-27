package nz.co.draconicartsautomata.tensura_anotherworld.people.world;

import nz.co.draconicartsautomata.nations.people.core.LifeStage;
import nz.co.draconicartsautomata.nations.people.data.PeopleCodecs;
import nz.co.draconicartsautomata.nations.people.world.Identity;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.people.People;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What SlimePack's people wear ({@code docs/design/12-people.md}, "As built: outfits"; the nations framework's
 * {@code PeopleHooks.outfit}): painted layers in place of the framework's tinted clothes, the textures
 * {@code textures/entity/person/outfit/<layer>_wide/_slim} (the "SlimePack People Outfits" canvas). A person wears
 * their race's dress by sex (human, elf, dwarf, beastfolk; an otherworlder child the school uniform it came in, a grown
 * otherworlder the human dress), a grown-up their work's piece over it (their job in a settlement, else a merchant's
 * trade; anyone who fights a guard's), and an elder the shawl last. Monster races are drawn by Forms as their creature,
 * so they get nothing here.
 */
public final class Outfits {
    /** Each race's dress: {male, female}. */
    private static final Map<String, String[]> DRESS = Map.of(
            "human", new String[]{"human_tunic", "human_dress"},
            "elf", new String[]{"elf_robe", "elf_gown"},
            "dwarf", new String[]{"dwarf_tunic", "dwarf_dress"},
            "beastfolk", new String[]{"beast_vest", "beast_wrap"},
            "otherworlder", new String[]{"otherworlder_gakuran", "otherworlder_sailor"});
    /** A settlement job's piece (nations' job ids), and a merchant trade's (vanilla professions). */
    private static final Map<String, String> WORK = Map.ofEntries(
            Map.entry("farmer", "farmer"), Map.entry("herder", "farmer"), Map.entry("shepherd", "farmer"),
            Map.entry("fisher", "hunter"), Map.entry("fisherman", "hunter"), Map.entry("forester", "hunter"),
            Map.entry("explorer", "hunter"), Map.entry("courier", "hunter"), Map.entry("fletcher", "hunter"),
            Map.entry("miner", "miner"), Map.entry("quarrier", "miner"), Map.entry("builder", "miner"), Map.entry("mason", "miner"),
            Map.entry("smith", "smith"), Map.entry("smelter", "smith"), Map.entry("crafter", "smith"),
            Map.entry("armorer", "smith"), Map.entry("weaponsmith", "smith"), Map.entry("toolsmith", "smith"),
            Map.entry("cook", "cook"), Map.entry("waiter", "cook"), Map.entry("butcher", "cook"),
            Map.entry("innkeeper", "merchant"), Map.entry("leatherworker", "merchant"),
            Map.entry("scholar", "scholar"), Map.entry("teacher", "scholar"), Map.entry("undertaker", "scholar"),
            Map.entry("librarian", "scholar"), Map.entry("cartographer", "scholar"),
            Map.entry("healer", "healer"), Map.entry("cleric", "healer"),
            Map.entry("guard", "guard"));

    private Outfits() {
    }

    /** What {@code p} wears now (empty: the framework's own clothes). */
    public static List<String> of(PersonEntity p) {
        if (!p.hasIdentity() || !(p.level() instanceof ServerLevel level)) return List.of();
        Identity id = p.identity();
        return dress(path(id.race()), id.sex() == PeopleCodecs.Sex.FEMALE, p.stage(), job(level, p), path(id.profession().orElse("")),
                p.fighter()).stream().map(s -> People.id("outfit/" + s).toString()).toList();
    }

    /**
     * The layers for a person (paths under {@code outfit/}, drawn in order): their race's dress, a grown-up's work piece
     * ({@code job}: a settlement job id, else {@code trade}: a villager profession; a fighter with neither is a guard),
     * an elder's shawl.
     */
    static List<String> dress(String race, boolean female, LifeStage stage, String job, String trade, boolean fighter) {
        String[] dress = DRESS.get(race.equals("otherworlder") && stage.grownUp() ? "human" : race);
        if (dress == null) return List.of();
        List<String> out = new ArrayList<>();
        out.add(dress[female ? 1 : 0]);
        if (stage.grownUp()) {
            String work = WORK.get(job);
            if (work == null) work = WORK.get(trade);
            if (work == null && fighter) work = "guard";
            if (work != null) out.add("job_" + work);
        }
        if (stage == LifeStage.ELDER) out.add("elder_shawl");
        return out;
    }

    /** Their job in the settlement they're a citizen of ("" for none). */
    private static String job(ServerLevel level, PersonEntity p) {
        for (NationRecord n : NationData.get(level.getServer()).all()) {
            NationRecord.Citizen c = n.citizens.get(p.getUUID());
            if (c != null) return path(c.job(n).id());
        }
        return "";
    }

    private static String path(String id) {
        return id.substring(id.indexOf(':') + 1);
    }
}
