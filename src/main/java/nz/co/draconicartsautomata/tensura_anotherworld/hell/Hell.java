package nz.co.draconicartsautomata.tensura_anotherworld.hell;

import nz.co.draconicartsautomata.tensura_anotherworld.hell.block.HellBlocks;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.gen.HellGen;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.world.HellDaemons;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.world.OldHell;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.gen.HellMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * The daemon realm after the anime's fourth season: Tensura's own dimension {@code tensura:hell} with solid ground, wilds of
 * gorges and islands, six rare domains under skies of their own and the Abyss below. Terrain and biomes are data, written by tools/hell/gen_world.py.
 */
public final class Hell {
   public static final ResourceKey<Level> DIMENSION = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
      ResourceLocation.fromNamespaceAndPath("tensura", "hell"));

   public Hell(IEventBus modBus) {
      HellBlocks.register(modBus);
      HellGen.register(modBus);
      HellDaemons.register(modBus);
      NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> OldHell.prepare(event.getServer()));
      NeoForge.EVENT_BUS.addListener((LevelEvent.Load event) -> {
         if (event.getLevel() instanceof ServerLevel level && level.dimension() == DIMENSION) {
            HellMap.remember(level.getSeed(), level.getChunkSource().randomState());
         }
      });
   }

   public static ResourceLocation id(String path) {
      return ResourceLocation.fromNamespaceAndPath("tensura_anotherworld", path);
   }
}
