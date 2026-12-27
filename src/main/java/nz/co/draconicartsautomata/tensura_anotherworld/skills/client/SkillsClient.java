package nz.co.draconicartsautomata.tensura_anotherworld.skills.client;

import nz.co.draconicartsautomata.esicore.client.CharacterTabs;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

/** Client side of the ultimates: the Ultimates page of the Character screen, the sight of life. */
public final class SkillsClient {
    public SkillsClient(IEventBus modBus) {
        CharacterTabs.register(Skills.MOD_ID + ":paths", 25, PathTab::new);
        NeoForge.EVENT_BUS.addListener(LifeSightLayer::onTick);
        NeoForge.EVENT_BUS.addListener(LifeSightLayer::onNameTag);
    }
}
