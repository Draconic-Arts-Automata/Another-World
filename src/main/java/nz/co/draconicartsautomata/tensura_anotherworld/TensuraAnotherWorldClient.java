package nz.co.draconicartsautomata.tensura_anotherworld;

import nz.co.draconicartsautomata.esicore.client.CharacterStyle;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.client.FormsClient;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.client.HellClient;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.client.MagiculesClient;
import nz.co.draconicartsautomata.tensura_anotherworld.people.client.PeopleClient;
import nz.co.draconicartsautomata.tensura_anotherworld.races.client.RacesClient;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.client.RebirthClient;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.client.SkillsClient;
import nz.co.draconicartsautomata.tensura_anotherworld.story.client.StoryClient;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.client.SubordinatesClient;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.client.SummonsClient;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/** Client side of Tensura: Another World: each part's screens, renderers and keys; the pack's palette for the Character screen. */
@Mod(value = TensuraAnotherWorld.MOD_ID, dist = Dist.CLIENT)
public final class TensuraAnotherWorldClient {
    public TensuraAnotherWorldClient(IEventBus modBus) {
        CharacterStyle.usePalette(ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, "character"));
        new MagiculesClient(modBus);
        new FormsClient(modBus);
        new RebirthClient(modBus);
        new SkillsClient(modBus);
        new RacesClient(modBus);
        new HellClient(modBus);
        new PeopleClient(modBus);
        new SubordinatesClient(modBus);
        new StoryClient(modBus);
        new SummonsClient();
    }
}
