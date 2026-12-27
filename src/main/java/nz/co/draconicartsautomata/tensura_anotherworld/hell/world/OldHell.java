package nz.co.draconicartsautomata.tensura_anotherworld.hell.world;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Worlds where Hell was visited before this version keep every finished chunk as it is, with whatever was built there.
 * Those chunks get the mark that vanilla gives to land from an older game version, so new land is blended onto them
 * instead of ending in a wall. Half-made chunks at the edge hold nothing of the player's and are made anew.
 */
public final class OldHell {
   private static final Logger LOG = LoggerFactory.getLogger(OldHell.class);
   /** Named after the last change that moved the land. A world that comes from an earlier one is marked once more. */
   private static final String DONE = "tensura_anotherworld_rare_domains";

   private OldHell() {
   }

   public static void prepare(MinecraftServer server) {
      Path folder = DimensionType.getStorageFolder(Hell.DIMENSION, server.getWorldPath(LevelResource.ROOT));
      Path done = folder.resolve(DONE);
      if (Files.exists(done)) {
         return;
      }
      try {
         Path regions = folder.resolve("region");
         int[] count = new int[2];
         if (Files.isDirectory(regions)) {
            mark(regions, count);
            LOG.info("Hell was rebuilt: {} chunks of the old land kept, {} unfinished ones will be made anew", count[0], count[1]);
         }
         Files.createDirectories(folder);
         Files.writeString(done, "The land of Hell made before the rebuild has been marked. Leave this file here.\n");
      } catch (IOException | RuntimeException e) {
         // the world still works without it: the old land then simply ends in a cliff
         LOG.error("Could not mark the old land of Hell", e);
      }
   }

   private static void mark(Path regions, int[] count) throws IOException {
      List<Path> files;
      try (Stream<Path> all = Files.list(regions)) {
         files = all.filter(p -> p.getFileName().toString().matches("r\\.-?\\d+\\.-?\\d+\\.mca")).toList();
      }
      RegionStorageInfo info = new RegionStorageInfo("hell", Hell.DIMENSION, "chunk");
      for (Path path : files) {
         if (Files.size(path) == 0L) {
            continue;
         }
         String[] name = path.getFileName().toString().split("\\.");
         int rx = Integer.parseInt(name[1]) << 5;
         int rz = Integer.parseInt(name[2]) << 5;
         try (RegionFile file = new RegionFile(info, path, regions, false)) {
            for (int i = 0; i < 1024; i++) {
               ChunkPos pos = new ChunkPos(rx + (i & 31), rz + (i >> 5));
               CompoundTag chunk;
               try (DataInputStream in = file.getChunkDataInputStream(pos)) {
                  if (in == null) {
                     continue;
                  }
                  chunk = NbtIo.read(in);
               }
               if (chunk.contains("blending_data")) {
                  continue;
               }
               if (chunk.getString("Status").equals("minecraft:full")) {
                  CompoundTag old = new CompoundTag();
                  old.putInt("min_section", -4);
                  old.putInt("max_section", 16);
                  chunk.put("blending_data", old);
                  try (DataOutputStream out = file.getChunkDataOutputStream(pos)) {
                     NbtIo.write(chunk, out);
                  }
                  count[0]++;
               } else {
                  file.clear(pos);
                  count[1]++;
               }
            }
            file.flush();
         }
      }
   }
}
