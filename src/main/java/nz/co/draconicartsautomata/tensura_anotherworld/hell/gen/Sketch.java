package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A whole building in memory, around its own middle; the pieces copy the part that lies in each chunk. */
final class Sketch {
   static final BlockState AIR = Blocks.AIR.defaultBlockState();

   /** Someone or something that belongs in the building: {@code lord}, {@code guard}, {@code servant} or {@code chest}. */
   record Mark(BlockPos at, String what) {
   }

   final Long2ObjectOpenHashMap<BlockState> blocks = new Long2ObjectOpenHashMap<>();
   final List<Mark> marks = new ArrayList<>();
   /** Floors at y 0 inside this distance get ground under them where the land falls away. */
   int founded = -1;

   void set(int x, int y, int z, BlockState state) {
      this.blocks.put(BlockPos.asLong(x, y, z), state);
   }

   void fill(int x, int y, int z, BlockState state) {
      this.blocks.putIfAbsent(BlockPos.asLong(x, y, z), state);
   }

   BlockState get(int x, int y, int z) {
      return this.blocks.get(BlockPos.asLong(x, y, z));
   }

   void mark(int x, int y, int z, String what) {
      this.marks.add(new Mark(new BlockPos(x, y, z), what));
   }

   void box(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
      for (int x = x0; x <= x1; x++) {
         for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
               this.set(x, y, z, state);
            }
         }
      }
   }

   void walls(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
      for (int x = x0; x <= x1; x++) {
         for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
               if (x == x0 || x == x1 || z == z0 || z == z1) {
                  this.set(x, y, z, state);
               }
            }
         }
      }
   }

   void disc(int cx, int y, int cz, double r, BlockState state) {
      int n = Mth.ceil(r);
      for (int x = -n; x <= n; x++) {
         for (int z = -n; z <= n; z++) {
            if (x * x + z * z <= r * r + 0.3) {
               this.set(cx + x, y, cz + z, state);
            }
         }
      }
   }

   void ring(int cx, int y, int cz, double r, double thick, BlockState state) {
      int n = Mth.ceil(r);
      for (int x = -n; x <= n; x++) {
         for (int z = -n; z <= n; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d <= r + 0.15 && d > r - thick) {
               this.set(cx + x, y, cz + z, state);
            }
         }
      }
   }

   void ball(Vec3 at, double r, BlockState state) {
      int n = Mth.ceil(r);
      int cx = Mth.floor(at.x);
      int cy = Mth.floor(at.y);
      int cz = Mth.floor(at.z);
      for (int x = -n; x <= n; x++) {
         for (int y = -n; y <= n; y++) {
            for (int z = -n; z <= n; z++) {
               double ex = cx + x + 0.5 - at.x;
               double ey = cy + y + 0.5 - at.y;
               double ez = cz + z + 0.5 - at.z;
               if (ex * ex + ey * ey + ez * ez <= r * r + 0.2) {
                  this.set(cx + x, cy + y, cz + z, state);
               }
            }
         }
      }
   }

   void line(Vec3 from, Vec3 to, double r0, double r1, BlockState state) {
      double length = from.distanceTo(to);
      Vec3 way = to.subtract(from).normalize();
      for (double t = 0.0; t <= length; t += 0.5) {
         this.ball(from.add(way.scale(t)), Mth.lerp(t / length, r0, r1), GrowthFeature.along(state, way));
      }
   }
}
