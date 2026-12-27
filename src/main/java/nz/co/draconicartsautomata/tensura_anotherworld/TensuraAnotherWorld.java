package nz.co.draconicartsautomata.tensura_anotherworld;

import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.Nation;
import nz.co.draconicartsautomata.tensura_anotherworld.people.People;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.Rebirth;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.Summons;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/**
 * Tensura: Another World - an addon for Tensura: Reincarnated. Its parts, each in its own package and set up here in
 * order: magicules (the world's magicule density and its conversion), skills (the story's ultimate skills),
 * subordinates (subordinates growing into skills, their presets and Thought Communication), forms (bodies, human
 * forms, transformations), rebirth (the soul's rebirth), people (people with lives and families, hamlets), nation
 * (Tensura's people in the nations framework mod, which founds and runs the nations), races (new races, the Spirit
 * World, longer lines) and summons (people who summon spirits and demons, and call players), with the quiet
 * advancements a pack's quests check ({@link Milestones}).
 */
@Mod(TensuraAnotherWorld.MOD_ID)
public final class TensuraAnotherWorld {
    public static final String MOD_ID = "tensura_anotherworld";

    public TensuraAnotherWorld(IEventBus modBus, ModContainer container) {
        new Magicules(modBus, container);
        new Skills(modBus);
        new Subordinates(modBus, container);
        new Forms(modBus);
        new Rebirth(modBus, container);
        new People(modBus, container);
        new Nation(modBus, container);
        new Races(modBus, container);
        new Summons(modBus, container);
        new Hell(modBus);
        new Milestones();
        new Story(modBus);
    }
}
