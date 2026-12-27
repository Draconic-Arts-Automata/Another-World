package nz.co.draconicartsautomata.tensura_anotherworld.hell.client;

import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.block.HellBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Whoever stands under the false mountain over Blanc's domain doesn't see it. */
public final class VeilView {
   static final ResourceLocation DOMAIN = Hell.id("hell_blood_meadow");
   private static volatile boolean under;

   private VeilView() {
   }

   public static boolean isUnder() {
      return under;
   }

   /** With the distant land gone, the loaded land has to fade into the sky by itself. */
   static void onFog(ViewportEvent.RenderFog event) {
      if (under && event.getMode() == FogRenderer.FogMode.FOG_TERRAIN && event.getType() == FogType.NONE) {
         float far = Minecraft.getInstance().gameRenderer.getRenderDistance();
         event.setNearPlaneDistance(far * 0.45F);
         event.setFarPlaneDistance(far * 0.98F);
         event.setCanceled(true);
      }
   }

   static void onModels(ModelEvent.ModifyBakingResult event) {
      event.getModels().replaceAll((id, model) -> id.id().equals(HellBlocks.VEIL.getId()) ? new Veil(model) : model);
   }

   static void onTick(ClientTickEvent.Post event) {
      Minecraft game = Minecraft.getInstance();
      ClientLevel level = game.level;
      boolean now = level != null && game.player != null && level.dimension() == Hell.DIMENSION
         && level.getBiome(BlockPos.containing(game.gameRenderer.getMainCamera().getPosition())).is(DOMAIN);
      if (now == under) {
         return;
      }
      under = now;
      if (level != null && level.dimension() == Hell.DIMENSION) {
         redraw(game, level);
      }
   }

   private static void redraw(Minecraft game, ClientLevel level) {
      ChunkPos middle = game.player.chunkPosition();
      int far = game.options.getEffectiveRenderDistance() + 1;
      for (int x = middle.x - far; x <= middle.x + far; x++) {
         for (int z = middle.z - far; z <= middle.z + far; z++) {
            if (!(level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) {
               continue;
            }
            for (int i = 0; i < chunk.getSectionsCount(); i++) {
               if (chunk.getSection(i).maybeHas(state -> state.is(HellBlocks.VEIL.get()))) {
                  game.levelRenderer.setSectionDirty(x, chunk.getSectionYFromSectionIndex(i), z);
               }
            }
         }
      }
   }

   private static final class Veil extends BakedModelWrapper<BakedModel> {
      private Veil(BakedModel model) {
         super(model);
      }

      @Override
      public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
         return under ? List.of() : super.getQuads(state, side, random);
      }

      @Override
      public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
         return under ? List.of() : super.getQuads(state, side, random, data, type);
      }
   }
}
