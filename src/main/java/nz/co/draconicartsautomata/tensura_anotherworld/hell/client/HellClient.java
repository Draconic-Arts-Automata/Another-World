package nz.co.draconicartsautomata.tensura_anotherworld.hell.client;

import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;

public final class HellClient {
   public HellClient(IEventBus modBus) {
      modBus.addListener((RegisterDimensionSpecialEffectsEvent event) -> event.register(HellSky.ID, new HellSky()));
      modBus.addListener(VeilView::onModels);
      NeoForge.EVENT_BUS.addListener(VeilView::onTick);
      NeoForge.EVENT_BUS.addListener(VeilView::onFog);
      // our renderers replace Tensura's, which are registered first because we load after it
      modBus.addListener(EventPriority.LOW, (EntityRenderersEvent.RegisterRenderers event) -> {
         event.registerEntityRenderer(MonsterEntityTypes.LESSER_DAEMON.get(), DaemonCoats.Lesser::new);
         event.registerEntityRenderer(MonsterEntityTypes.GREATER_DAEMON.get(), DaemonCoats.Greater::new);
      });
   }
}
