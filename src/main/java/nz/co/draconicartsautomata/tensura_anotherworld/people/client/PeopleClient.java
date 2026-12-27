package nz.co.draconicartsautomata.tensura_anotherworld.people.client;

import nz.co.draconicartsautomata.esicore.client.CharacterTabs;
import nz.co.draconicartsautomata.nations.Nations;
import nz.co.draconicartsautomata.nations.client.MembershipTab;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.people.People;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client side of People: our peoples' persons are drawn as the framework draws its own; the Character screen's Allegiance page. */
public final class PeopleClient {
    public PeopleClient(IEventBus modBus) {
        CharacterTabs.register(Nations.MOD_ID + ":membership", 37, () -> new MembershipTab(Component.translatable("screen.tensura_anotherworld.allegiance.title")));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> People.KINDS.values().forEach(kind ->
                event.registerEntityRenderer(kind.get(), PeopleClient::framework)));
    }

    @SuppressWarnings("unchecked")
    private static EntityRenderer<PersonEntity> framework(EntityRendererProvider.Context context) {
        return ((EntityRendererProvider<PersonEntity>) EntityRenderers.PROVIDERS.get(nz.co.draconicartsautomata.nations.people.People.PERSON.get())).create(context);
    }
}
