package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import nz.co.draconicartsautomata.tensura_anotherworld.hell.block.HellBlocks;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

/** The drawings of the six seats and of the old battlefield's middle. y 0 is the ground's top block. */
final class HellPlaces {
   /** How high the white palace hangs over the meadow. */
   private static final int LIFT = 58;

   private HellPlaces() {
   }

   static int reach(HellPlace.Kind kind) {
      return switch (kind) {
         case WHITE_PALACE -> 40;
         case CRIMSON_KEEP, BROKEN_THRONE -> 26;
         default -> 20;
      };
   }

   static int top(HellPlace.Kind kind) {
      return switch (kind) {
         case WHITE_PALACE -> LIFT + 52;
         case THORN_SHRINE -> 74;
         case STILL_SPIRE -> 66;
         default -> 46;
      };
   }

   static Sketch draw(HellPlace.Kind kind, RandomSource random) {
      Sketch s = new Sketch();
      switch (kind) {
         case WHITE_PALACE -> whitePalace(s, random);
         case THORN_SHRINE -> thornShrine(s, random);
         case BROKEN_THRONE -> brokenThrone(s, random);
         case CRIMSON_KEEP -> crimsonKeep(s);
         case STILL_SPIRE -> stillSpire(s, random);
         case HOLLOW_CAP -> hollowCap(s, random);
         case EMPTY_SEAT -> emptySeat(s, random);
      }
      return s;
   }

   private static BlockState of(Block block) {
      return block.defaultBlockState();
   }

   private static BlockState stairs(Block block, Direction up) {
      return of(block).setValue(StairBlock.FACING, up);
   }

   private static void chest(Sketch s, int x, int y, int z, Direction facing) {
      s.set(x, y, z, of(Blocks.CHEST).setValue(ChestBlock.FACING, facing));
      s.mark(x, y, z, "chest");
   }

   private static void throne(Sketch s, int x, int y, int z, Block block, Block back, int high) {
      s.set(x, y, z, stairs(block, Direction.NORTH));
      s.set(x - 1, y, z, stairs(block, Direction.WEST));
      s.set(x + 1, y, z, stairs(block, Direction.EAST));
      for (int i = 0; i < high; i++) {
         s.set(x, y + i, z - 1, of(back));
         if (i < high - 1) {
            s.set(x - 1, y + i, z - 1, of(back));
            s.set(x + 1, y + i, z - 1, of(back));
         }
      }
   }

   // --- Testarossa: a white bowl between ten swept blades, hanging in the sky, with rings of rubble around it --------
   private static void whitePalace(Sketch s, RandomSource random) {
      BlockState stone = of(HellBlocks.PALACE_STONE.get());
      BlockState relief = of(HellBlocks.PALACE_RELIEF.get());
      int deck = LIFT;
      for (int y = -22; y <= 0; y++) { // the bowl, with a hall inside
         double r = 17.0 * Math.pow((y + 23) / 23.0, 0.42);
         boolean band = y == -3 || y == -4 || y == -11;
         s.disc(0, deck + y, 0, r, band ? relief : stone);
         if (y >= -9 && y <= -2) {
            s.disc(0, deck + y, 0, r - 3.0, Sketch.AIR);
         }
      }
      s.disc(0, deck - 10, 0, 11.5, of(Blocks.CALCITE));
      s.ring(0, deck - 10, 0, 8.0, 1.0, relief);
      s.ring(0, deck + 1, 0, 17.0, 1.0, of(HellBlocks.PALACE_SLAB.get()));
      s.ring(0, deck, 0, 13.0, 1.0, relief);
      for (int i = 0; i < 10; i++) { // the blades
         double a = Math.PI * 2.0 * (i + 0.5) / 10.0;
         double outX = Math.cos(a);
         double outZ = Math.sin(a);
         for (double t = -1.0; t <= 1.0; t += 0.012) {
            double y = t < 0.0 ? t * 38.0 : t * (22.0 + i % 3 * 5);
            double r = t < 0.0 ? 20.5 - 9.0 * t * t : 20.5 - 7.0 * t * t;
            double wide = 3.2 * Math.pow(1.0 - Math.abs(t), 0.6);
            double deep = 1.4 * (1.0 - 0.6 * Math.abs(t));
            for (double across = -wide; across <= wide; across += 0.5) {
               for (double in = -deep; in <= deep; in += 0.5) {
                  double keel = in + Math.abs(across) * 0.45; // sharp on the outside
                  int x = Mth.floor(outX * (r - keel) - outZ * across + 0.5);
                  int z = Mth.floor(outZ * (r - keel) + outX * across + 0.5);
                  s.set(x, deck + Mth.floor(y), z, Math.abs(across) < 0.4 && Math.abs(t) < 0.6 ? relief : stone);
               }
            }
         }
      }
      // two gates in the parapet where the rubble paths arrive
      for (int side = -1; side <= 1; side += 2) {
         s.box(side * 14 - 3, deck + 1, -2, side * 14 + 3, deck + 4, 2, Sketch.AIR);
         s.box(Math.min(side * 15, side * 25), deck + 1, -2, Math.max(side * 15, side * 25), deck + 4, 2, Sketch.AIR);
         s.box(Math.min(side * 15, side * 23), deck, -1, Math.max(side * 15, side * 23), deck, 1, stone);
      }
      // the organ-pipe spires at the back
      for (int x = -6; x <= 6; x++) {
         for (int z = -12; z <= -6; z++) {
            double off = Math.abs(x) + Math.abs(z + 9) * 0.8;
            int high = (int)(44 - off * 6.2 - random.nextInt(5));
            for (int y = 1; y <= high && off <= 7.0; y++) {
               s.set(x, deck + y, z, (x + z) % 2 == 0 ? of(HellBlocks.FLUTED_COLUMN.get()) : stone);
            }
         }
      }
      // the open music room at the front: curtains between columns, a dome, the piano
      int cz = 5;
      for (int i = 0; i < 8; i++) {
         double a = Math.PI * 2.0 * (i + 0.5) / 8.0;
         int x = (int)Math.round(Math.cos(a) * 5.6);
         int z = cz + (int)Math.round(Math.sin(a) * 5.6);
         for (int y = 1; y <= 8; y++) {
            s.set(x, deck + y, z, of(HellBlocks.FLUTED_COLUMN.get()));
         }
         s.set(x, deck + 7, z + (z > cz ? -1 : 1), of(Blocks.LIGHT_BLUE_WOOL));
      }
      s.ring(0, deck + 9, cz, 6.4, 2.2, stone);
      s.ring(0, deck + 8, cz, 5.4, 1.0, of(Blocks.PURPLE_WOOL));
      s.ring(0, deck + 10, cz, 5.0, 2.0, relief);
      s.disc(0, deck + 11, cz, 3.4, stone);
      s.disc(0, deck + 12, cz, 1.4, stone);
      s.set(0, deck + 10, cz, of(Blocks.CHAIN));
      s.set(0, deck + 9, cz, of(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
      s.disc(0, deck, cz, 4.4, of(Blocks.CALCITE));
      piano(s, 0, deck + 1, cz);
      // the stair down into the hall
      for (int i = 0; i <= 9; i++) {
         for (int x = 8; x <= 9; x++) {
            s.box(x, deck - i, i - 5, x, deck - i + 4, i - 5, Sketch.AIR);
         }
      }
      for (int i = 0; i <= 9; i++) {
         for (int x = 8; x <= 9; x++) {
            s.set(x, deck - i, i - 5, stairs(HellBlocks.PALACE_STAIRS.get(), Direction.NORTH));
         }
      }
      // the hall: throne, red carpet, lamps
      s.box(-1, deck - 9, -6, 1, deck - 9, 7, of(Blocks.RED_CARPET));
      s.box(-3, deck - 9, -9, 3, deck - 9, -7, stone);
      throne(s, 0, deck - 8, -7, HellBlocks.PALACE_STAIRS.get(), HellBlocks.PALACE_RELIEF.get(), 5);
      for (int side = -1; side <= 1; side += 2) {
         for (int z = -5; z <= 5; z += 5) {
            for (int y = -9; y <= -2; y++) {
               s.set(side * 6, deck + y, z, of(HellBlocks.FLUTED_COLUMN.get()));
            }
            s.set(side * 5, deck - 2, z, of(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
         }
         chest(s, side * 3, deck - 8, -8, Direction.SOUTH);
      }
      s.mark(0, deck - 9, -4, "lord");
      s.mark(-4, deck + 1, 0, "guard");
      s.mark(4, deck + 1, 0, "guard");
      s.mark(-4, deck - 9, 2, "guard");
      s.mark(3, deck - 9, 4, "servant");
      s.mark(-3, deck - 9, 6, "servant");
      // the rings of rubble double as the way up: two spirals from the meadow to the gates
      for (int side = 0; side < 2; side++) {
         double end = side * Math.PI;
         double turns = Math.PI * 2.4;
         int steps = 130;
         for (int i = -28; i <= steps; i++) { // it begins under the ground, in case the meadow falls away here
            double t = (double)i / steps;
            double a = end - turns * (1.0 - t);
            double r = 36.0 - 11.0 * t;
            int x = (int)Math.round(Math.cos(a) * r);
            int z = (int)Math.round(Math.sin(a) * r);
            int y = (int)Math.round(1 + (deck - 1) * t);
            slabOfRubble(s, x, y, z, random, stone);
            if (i >= 0 && i % 5 == 0) { // loose bits beside the path
               double b = r + 3.0 + random.nextInt(2);
               int lx = (int)Math.round(Math.cos(a) * b);
               int lz = (int)Math.round(Math.sin(a) * b);
               s.fill(lx, y + random.nextInt(5) - 2, lz, random.nextBoolean() ? stone : of(HellBlocks.PALACE_SLAB.get()));
            }
         }
         for (int i = -28; i <= 37; i++) { // and where the meadow rises instead, it runs through a cutting
            double t = (double)i / steps;
            double a = end - turns * (1.0 - t);
            double r = 36.0 - 11.0 * t;
            for (int x = -1; x <= 1; x++) {
               for (int z = -1; z <= 1; z++) {
                  for (int up = 1; up <= 9; up++) {
                     s.fill((int)Math.round(Math.cos(a) * r) + x, (int)Math.round(1 + (deck - 1) * t) + up, (int)Math.round(Math.sin(a) * r) + z, Sketch.AIR);
                  }
               }
            }
         }
      }
   }

   private static void slabOfRubble(Sketch s, int x, int y, int z, RandomSource random, BlockState stone) {
      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            if (Math.abs(dx) + Math.abs(dz) < 2 || random.nextInt(3) > 0) {
               s.fill(x + dx, y, z + dz, stone);
            }
         }
      }
      s.fill(x, y - 1, z, stone);
      if (random.nextInt(3) == 0) {
         s.fill(x, y - 2, z, stone);
      }
   }

   private static void piano(Sketch s, int x, int y, int z) {
      s.box(x - 2, y, z, x + 1, y, z + 1, of(Blocks.POLISHED_BLACKSTONE));
      s.set(x - 2, y, z + 2, of(Blocks.POLISHED_BLACKSTONE));
      s.set(x - 1, y, z + 2, of(Blocks.POLISHED_BLACKSTONE));
      for (int i = -2; i <= 1; i++) { // the keys
         s.set(x + i, y, z - 1, of(Blocks.QUARTZ_SLAB).setValue(SlabBlock.TYPE, SlabType.TOP));
      }
      s.set(x, y + 1, z + 1, of(Blocks.POLISHED_BLACKSTONE_SLAB));
      s.set(x - 1, y + 1, z + 1, of(Blocks.POLISHED_BLACKSTONE_SLAB));
      s.set(x - 2, y + 1, z + 1, of(Blocks.NOTE_BLOCK));
      s.set(x - 1, y, z - 3, stairs(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.NORTH));
   }

   // --- Ultima: a small black shrine on top of a pillar of thorned roots ----------------------------------------------
   /** The way up to the shrine: one long root winds around the pillar, wide enough to walk. It arrives in the south. */
   private static void windingRoot(Sketch s, int top, BlockState root, double start) {
      double turns = 2.6 * Math.PI * 2.0;
      for (double t = start; t <= 1.0; t += 0.004) {
         double a = Math.PI * 0.5 + turns * (t - 1.0);
         int y = (int)Math.floor(1 + (top - 1) * t);
         for (double r = 8.0; r <= 10.5; r += 0.5) {
            int x = Mth.floor(Math.cos(a) * r + 0.5);
            int z = Mth.floor(Math.sin(a) * r + 0.5);
            for (int clear = 1; clear <= 3; clear++) {
               s.set(x, y + clear, z, Sketch.AIR);
            }
            s.set(x, y, z, root);
            s.fill(x, y - 1, z, root);
         }
      }
   }

   private static void thornShrine(Sketch s, RandomSource random) {
      BlockState root = of(HellBlocks.THORNROOT.get());
      s.founded = 11; // even ground at the foot, so that the way up can be stepped onto
      for (int y = 1; y <= 4; y++) {
         s.disc(0, y, 0, 11.0, Sketch.AIR);
      }
      s.disc(0, 0, 0, 11.0, root);
      BlockState thorn = of(HellBlocks.THORN.get());
      int top = 46;
      for (int i = 0; i < 9; i++) {
         double phase = Math.PI * 2.0 * i / 9.0;
         double wobble = random.nextDouble() * 6.0;
         Vec3 before = null;
         for (double y = -14.0; y <= top; y += 0.6) {
            double up = Math.max(0.0, y / top);
            double r = 5.0 + 4.0 * Math.pow(1.0 - Math.min(1.0, up * 2.5), 2.0) + 2.0 * Math.pow(up, 4.0) + 0.5 * Math.sin(y * 0.3 + wobble);
            double a = phase + up * 2.6;
            Vec3 at = new Vec3(Math.cos(a) * r + 0.5, y, Math.sin(a) * r + 0.5);
            Vec3 way = before == null ? new Vec3(0, 1, 0) : at.subtract(before);
            s.ball(at, 1.7 - 0.4 * up, GrowthFeature.along(root, way));
            before = at;
         }
      }
      s.box(-3, -8, -3, 3, top, 3, root);
      windingRoot(s, top, root, 0.0);
      for (int i = 0; i < 16; i++) { // hooked thorns outside the path
         double a = random.nextDouble() * Math.PI * 2.0;
         double y = 5 + random.nextInt(top - 8);
         Vec3 p = new Vec3(Math.cos(a) * 11.2, y, Math.sin(a) * 11.2);
         Vec3 d = new Vec3(Math.cos(a), -0.2, Math.sin(a));
         for (int k = 0; k < 11; k++) {
            if (p.x * p.x + p.z * p.z > 340.0) {
               break;
            }
            Vec3 at = p;
            int n = k < 4 ? 1 : 0;
            for (int q = -n; q <= n; q++) {
               s.fill(Mth.floor(at.x), Mth.floor(at.y) + q, Mth.floor(at.z), root);
            }
            d = d.add(0.0, 0.11, 0.0);
            p = p.add(d.normalize().scale(0.8));
         }
         s.fill(Mth.floor(p.x), Mth.floor(p.y), Mth.floor(p.z), thorn);
      }
      s.disc(0, top, 0, 10.0, root);
      for (int y = 1; y <= 4; y++) {
         s.disc(0, top + y, 0, 10.5, Sketch.AIR);
      }
      for (int i = 0; i < 11; i++) { // a crown of thorns, open to the south where the path arrives
         double a = Math.PI * 2.0 * i / 11.0;
         double from = Mth.wrapDegrees(Math.toDegrees(a) - 90.0);
         if (from < -100.0 || from > 28.0) {
            s.line(new Vec3(Math.cos(a) * 10, top, Math.sin(a) * 10), new Vec3(Math.cos(a) * 13, top + 5 + random.nextInt(6), Math.sin(a) * 13), 1.2, 0.3, root);
         }
      }
      windingRoot(s, top, root, 0.85); // cut its last steps out of the platform again
      // the shrine
      BlockState brick = of(Blocks.POLISHED_BLACKSTONE_BRICKS);
      BlockState tile = of(Blocks.DEEPSLATE_TILES);
      int f = top;
      s.box(-5, f, -7, 5, f, 4, tile);
      s.walls(-4, f + 1, -6, 4, f + 7, 2, brick);
      s.box(-3, f + 1, -5, 3, f + 7, 1, Sketch.AIR);
      s.box(-1, f + 1, 2, 1, f + 4, 2, Sketch.AIR);
      s.set(0, f + 5, 2, Sketch.AIR);
      for (int side = -1; side <= 1; side += 2) {
         for (int z = -4; z <= 0; z += 2) {
            for (int y = 2; y <= 5; y++) {
               s.set(side * 4, f + y, z, of(Blocks.PURPLE_STAINED_GLASS));
            }
         }
         for (int z = -6; z <= 2; z += 8) { // pinnacles
            for (int y = 1; y <= 11; y++) {
               s.set(side * 4, f + y, z, brick);
            }
            s.set(side * 4, f + 12, z, of(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
            s.set(side * 4, f + 13, z, of(Blocks.SOUL_LANTERN));
         }
         s.set(side * 2, f + 1, 3, of(Blocks.SOUL_LANTERN));
      }
      for (int i = 0; i <= 4; i++) { // a steep roof
         s.box(-4 + i, f + 8 + i * 2, -6, 4 - i, f + 8 + i * 2, 2, tile);
         s.box(-4 + i, f + 9 + i * 2, -6, 4 - i, f + 9 + i * 2, 2, tile);
         if (i < 3) {
            s.box(-3 + i, f + 8 + i * 2, -5, 3 - i, f + 9 + i * 2, 1, Sketch.AIR);
         }
      }
      s.set(0, f + 18, -2, of(Blocks.POLISHED_BLACKSTONE_BRICK_WALL));
      s.set(0, f + 19, -2, of(Blocks.LIGHTNING_ROD));
      s.box(0, f + 1, -3, 0, f + 1, 1, of(Blocks.PURPLE_CARPET));
      throne(s, 0, f + 1, -4, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE, 4);
      s.set(0, f + 7, -2, of(Blocks.SOUL_LANTERN).setValue(LanternBlock.HANGING, true));
      s.set(0, f + 8, -2, of(Blocks.CHAIN));
      chest(s, 3, f + 1, -5, Direction.SOUTH);
      chest(s, -3, f + 1, -5, Direction.SOUTH);
      s.mark(0, f + 1, -1, "lord");
      s.mark(-6, f + 1, 4, "guard");
      s.mark(6, f + 1, 4, "guard");
   }

   // --- Carrera: a black window frame, half fallen, on a crag in the middle of a field she keeps blowing up ------------
   private static void brokenThrone(Sketch s, RandomSource random) {
      s.founded = 20;
      BlockState rock = of(HellBlocks.GILDED_ROCK.get());
      BlockState black = of(Blocks.POLISHED_BLACKSTONE);
      for (int y = 1; y <= 26; y++) {
         s.disc(0, y, 0, 17.0, Sketch.AIR);
      }
      s.disc(0, 0, 0, 18.0, rock);
      for (int y = 0; y <= 6; y++) { // the crag, stepped so that it can be climbed from the south
         for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
               double r = 9.5 - y * 0.75 + 0.8 * Math.sin(Math.atan2(z, x) * 5.0 + y);
               if (x * x + (z + 3) * (z + 3) <= r * r) {
                  s.set(x, y, z, (x * 7 + z * 3 + y * 5) % 11 == 0 ? of(HellBlocks.GILDED_SAND.get()) : rock);
               }
            }
         }
      }
      for (int i = 0; i <= 6; i++) {
         s.box(-1, i, 7 - i, 1, i, 7 - i, of(Blocks.POLISHED_BLACKSTONE_BRICKS));
         s.box(-1, i + 1, 7 - i, 1, i + 4, 7 - i, Sketch.AIR);
         s.box(-1, 0, 7 - i, 1, i, 7 - i, rock);
         s.box(-1, i, 7 - i, 1, i, 7 - i, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH));
      }
      s.box(-4, 6, -7, 4, 6, 0, of(Blocks.POLISHED_BLACKSTONE_BRICKS));
      s.box(-4, 7, -6, 4, 12, 0, Sketch.AIR);
      // the frame: a lattice of black beams, leaning, with the right side torn off
      for (int x = -8; x <= 8; x++) {
         for (int y = 0; y <= 19; y++) {
            boolean beam = Math.floorMod(x, 4) == 0 || y % 5 == 0;
            boolean torn = x > 2 && y > 14 - (x - 2) * 2 + (x * 5 + y * 3) % 3;
            if (beam && !torn) {
               s.set(x, 5 + y, -8 - y / 7, black);
               if (y % 5 == 0 && Math.floorMod(x, 4) == 0) {
                  s.set(x, 5 + y, -7 - y / 7, black);
               }
            }
         }
      }
      s.line(new Vec3(9, 1, 2), new Vec3(16, 5, -6), 0.8, 0.8, black);
      s.line(new Vec3(8, 1, -10), new Vec3(14, 2, -13), 0.8, 0.4, black);
      throne(s, 0, 7, -5, Blocks.POLISHED_BLACKSTONE_STAIRS, Blocks.GILDED_BLACKSTONE, 4);
      BlockState column = of(HellBlocks.FLUTED_COLUMN.get());
      for (int i = 0; i < 9; i++) { // the ring of columns, none of them straight any more
         double a = Math.PI * 2.0 * (i + 0.5) / 9.0;
         Vec3 foot = new Vec3(Math.cos(a) * 15.0, -2.0, Math.sin(a) * 15.0);
         double lean = random.nextDouble() * 0.45;
         double way = random.nextDouble() * Math.PI * 2.0;
         double high = 7 + random.nextInt(12);
         s.line(foot, foot.add(Math.cos(way) * lean * high, high, Math.sin(way) * lean * high), 1.1, 1.1, column);
      }
      for (int i = 0; i < 12; i++) { // and pieces still hanging in the air from the last blast
         Vec3 at = new Vec3(random.nextInt(41) - 20, 24 + random.nextInt(16), random.nextInt(41) - 20);
         s.line(at, at.add(random.nextInt(5) - 2, random.nextInt(5) - 2, random.nextInt(5) - 2 + 0.5), 0.7, 0.7, random.nextInt(3) == 0 ? rock : column);
      }
      for (int[] hole : new int[][]{{10, 9, 4}, {-11, 8, 5}}) {
         for (int y = 0; y >= -3; y--) {
            s.disc(hole[0], y, hole[1], hole[2] + y, Sketch.AIR);
         }
         s.disc(hole[0], -4, hole[1], 2.0, of(Blocks.MAGMA_BLOCK));
      }
      chest(s, 3, 7, -6, Direction.SOUTH);
      chest(s, -3, 7, -6, Direction.SOUTH);
      s.mark(0, 7, -2, "lord");
      s.mark(-5, 1, 11, "guard");
      s.mark(5, 1, 12, "guard");
      s.mark(0, 1, 13, "servant");
   }

   // --- Our own: a keep of obsidian and red brick inside a ring of lava ---------------------------------------------------
   private static void crimsonKeep(Sketch s) {
      s.founded = 25;
      BlockState brick = of(Blocks.RED_NETHER_BRICKS);
      BlockState dark = of(Blocks.POLISHED_BLACKSTONE_BRICKS);
      for (int y = 1; y <= 30; y++) {
         s.disc(0, y, 0, 20.0, Sketch.AIR);
      }
      s.disc(0, 0, 0, 24.0, of(Blocks.BLACKSTONE));
      s.ring(0, 0, 0, 22.0, 3.0, of(Blocks.LAVA));
      s.ring(0, -1, 0, 23.0, 5.0, of(Blocks.OBSIDIAN));
      s.box(-2, 0, 17, 2, 0, 24, dark);
      s.box(-2, 1, 17, 2, 5, 24, Sketch.AIR);
      s.box(-12, 0, -12, 12, 0, 12, dark);
      s.walls(-12, 1, -12, 12, 13, 12, brick);
      s.walls(-12, 7, -12, 12, 7, 12, dark);
      s.box(-11, 14, -11, 11, 14, 11, dark);
      for (int i = -12; i <= 12; i += 2) { // battlements
         for (int e = -12; e <= 12; e += 24) {
            s.set(i, 14, e, brick);
            s.set(e, 14, i, brick);
            s.set(i, 15, e, brick);
            s.set(e, 15, i, brick);
         }
      }
      for (int i = -8; i <= 8; i += 4) {
         for (int y = 3; y <= 6; y++) {
            s.set(i, y, -12, of(Blocks.RED_STAINED_GLASS));
            s.set(-12, y, i, of(Blocks.RED_STAINED_GLASS));
            s.set(12, y, i, of(Blocks.RED_STAINED_GLASS));
         }
      }
      for (int tx = -12; tx <= 12; tx += 24) {
         for (int tz = -12; tz <= 12; tz += 24) { // four towers with obsidian heads
            for (int y = 0; y <= 20; y++) {
               s.disc(tx, y, tz, 3.4, y % 7 == 0 ? dark : brick);
            }
            for (int y = 0; y <= 8; y++) {
               s.disc(tx, 21 + y, tz, 3.8 * (1.0 - y / 9.0), y == 8 ? of(Blocks.CRYING_OBSIDIAN) : of(Blocks.OBSIDIAN));
            }
         }
      }
      s.box(-2, 1, 12, 2, 5, 12, Sketch.AIR); // the gate
      s.box(-3, 1, 12, -3, 6, 13, dark);
      s.box(3, 1, 12, 3, 6, 13, dark);
      s.box(-3, 6, 12, 3, 6, 13, dark);
      s.box(-1, 1, -6, 1, 1, 10, of(Blocks.RED_CARPET));
      for (int side = -1; side <= 1; side += 2) {
         for (int z = -7; z <= 7; z += 7) {
            for (int y = 1; y <= 13; y++) {
               s.set(side * 6, y, z, of(Blocks.POLISHED_BASALT));
            }
            s.set(side * 5, 9, z, of(Blocks.SHROOMLIGHT));
            s.set(side * 6, 9, z, of(Blocks.SHROOMLIGHT));
         }
      }
      s.box(-4, 1, -11, 4, 1, -8, dark);
      s.box(-1, 1, -7, 1, 1, -7, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH));
      throne(s, 0, 2, -9, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.OBSIDIAN, 6);
      chest(s, -4, 2, -10, Direction.SOUTH);
      chest(s, 4, 2, -10, Direction.SOUTH);
      s.mark(0, 1, -4, "lord");
      s.mark(-3, 1, 3, "guard");
      s.mark(3, 1, 3, "guard");
      s.mark(-3, 1, 15, "guard");
      s.mark(3, 1, 15, "servant");
   }

   // --- Our own: a hollow spire of rainstone, with slits of blue glass, with a stair inside -------------------------------------------------------------
   private static void stillSpire(Sketch s, RandomSource random) {
      s.founded = 14;
      double phase = random.nextDouble() * 6.0;
      for (int y = -4; y <= 62; y++) {
         double r = y < 0 ? 12.0 : 11.0 * Math.pow(1.0 - y / 63.0, 0.62);
         for (int x = -14; x <= 14; x++) {
            for (int z = -14; z <= 14; z++) {
               double a = Math.atan2(z, x);
               double d = Math.sqrt(x * x + z * z);
               double facet = r * (1.0 + 0.16 * Math.abs(Math.sin(a * 3.0 + phase)) - 0.06);
               if (d <= facet) {
                  boolean vein = Math.sin(a * 6.0 + y * 0.35) > 0.8;
                  s.set(x, y, z, of(vein ? Blocks.BLUE_STAINED_GLASS : HellBlocks.RAINSTONE.get()));
               }
               if (y >= 1 && y <= 33 && d <= 5.4) {
                  s.set(x, y, z, Sketch.AIR);
               }
            }
         }
      }
      s.disc(0, 0, 0, 5.6, of(Blocks.POLISHED_DEEPSLATE));
      for (int y = 1; y < 24; y++) { // the stair: one step up for every eighth of a turn
         double a = y * Math.PI / 6.0;
         for (double r = 2.6; r <= 5.4; r += 0.5) {
            for (double w = 0.0; w <= Math.PI / 6.0; w += 0.08) {
               s.set((int)Math.round(Math.cos(a + w) * r), y, (int)Math.round(Math.sin(a + w) * r), of(HellBlocks.RAINSTONE.get()));
            }
         }
      }
      s.disc(0, 24, 0, 5.4, of(Blocks.POLISHED_DEEPSLATE));
      for (int y = 21; y <= 24; y++) { // the last quarter turn stays open
         double a = y * Math.PI / 6.0;
         for (double r = 2.6; r <= 5.4; r += 0.5) {
            for (double w = 0.0; w <= Math.PI / 6.0; w += 0.08) {
               int x = (int)Math.round(Math.cos(a + w) * r);
               int z = (int)Math.round(Math.sin(a + w) * r);
               s.set(x, y, z, of(HellBlocks.RAINSTONE.get()));
               for (int up = 1; up <= 3; up++) {
                  s.set(x, y + up, z, Sketch.AIR);
               }
            }
         }
      }
      s.disc(0, 0, 0, 2.2, of(Blocks.WATER)); // a still pool, lit from below
      s.disc(0, -1, 0, 2.2, of(HellBlocks.RAINSTONE.get()));
      s.set(0, -1, 0, of(Blocks.SEA_LANTERN));
      s.set(0, 34, 0, of(Blocks.SEA_LANTERN));
      s.set(0, 24, 0, of(Blocks.SEA_LANTERN));
      s.box(-1, 1, 5, 1, 4, 14, Sketch.AIR); // the way in
      s.box(-1, 0, 5, 1, 0, 14, of(Blocks.POLISHED_DEEPSLATE));
      // Bleu's seat, against the wall away from the stair
      s.set(-3, 25, 0, stairs(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.WEST));
      for (int side = -1; side <= 1; side++) {
         if (side != 0) {
            s.set(-3, 25, side, of(Blocks.CHISELED_DEEPSLATE));
         }
         for (int up = 0; up < (side == 0 ? 5 : 3); up++) {
            s.set(-4, 25 + up, side, of(side == 0 && up > 0 ? Blocks.LAPIS_BLOCK : HellBlocks.RAINSTONE.get()));
         }
      }
      chest(s, 0, 25, -3, Direction.SOUTH);
      for (int i = 0; i < 7; i++) { // smaller shards around the foot
         double a = Math.PI * 2.0 * i / 7.0 + 0.9;
         if (Math.abs(Mth.wrapDegrees(Math.toDegrees(a) - 90.0)) < 22.0) {
            continue;
         }
         Vec3 foot = new Vec3(Math.cos(a) * 12.5, -3, Math.sin(a) * 12.5);
         s.line(foot, foot.add(Math.cos(a) * 5.0, 9 + random.nextInt(12), Math.sin(a) * 5.0), 2.2, 0.3, of(HellBlocks.RAINSTONE.get()));
      }
      s.mark(1, 25, 1, "lord");
      s.mark(0, 1, 11, "guard");
      s.mark(0, 1, 4, "guard");
   }

   // --- Our own: a giant rot cap, hollowed out -------------------------------------------------------------------------------
   private static void hollowCap(Sketch s, RandomSource random) {
      s.founded = 8;
      BlockState root = of(HellBlocks.THORNROOT.get());
      BlockState cap = of(HellBlocks.ROT_CAP.get());
      for (int y = -4; y <= 22; y++) {
         double r = 5.4 + 3.0 * Math.pow(1.0 - Math.min(1.0, Math.max(0, y) / 8.0), 2.0);
         s.disc(0, y, 0, r, root);
         if (y >= 1) {
            s.disc(0, y, 0, 4.0, Sketch.AIR);
         }
      }
      for (int x = -18; x <= 18; x++) {
         for (int z = -18; z <= 18; z++) {
            double d = Math.sqrt(x * x + z * z) / 17.5;
            if (d > 1.0) {
               continue;
            }
            int up = 22 + (int)Math.round(13.0 * Math.sqrt(1.0 - d * d));
            int low = d > 0.75 ? up - 4 - (d > 0.9 ? random.nextInt(4) : 0) : 22;
            for (int y = low; y <= up; y++) {
               boolean room = d < 0.66 && y > 22 && y < up - 2;
               s.set(x, y, z, room ? Sketch.AIR : y == 22 && d < 0.72 ? root : cap);
            }
         }
      }
      for (int y = 1; y <= 22; y++) { // the stair winds up the inside of the stem
         double a = y * Math.PI / 5.0;
         for (double r = 1.6; r <= 4.0; r += 0.4) {
            for (double w = 0.0; w <= Math.PI / 5.0; w += 0.08) {
               int x = (int)Math.round(Math.cos(a + w) * r);
               int z = (int)Math.round(Math.sin(a + w) * r);
               s.set(x, y, z, root);
               for (int k = 1; k <= 3 && y >= 19; k++) {
                  s.set(x, y + k, z, Sketch.AIR);
               }
            }
         }
      }
      s.box(-1, 1, 3, 1, 3, 9, Sketch.AIR);
      s.set(0, 1, 0, of(Blocks.VERDANT_FROGLIGHT));
      for (int i = 0; i < 6; i++) {
         double a = Math.PI * 2.0 * i / 6.0;
         s.set((int)Math.round(Math.cos(a) * 9), 22, (int)Math.round(Math.sin(a) * 9), of(Blocks.VERDANT_FROGLIGHT));
      }
      throne(s, 0, 23, -8, Blocks.MOSSY_STONE_BRICK_STAIRS, HellBlocks.THORNROOT.get(), 4);
      chest(s, 3, 23, -8, Direction.SOUTH);
      chest(s, -3, 23, -8, Direction.SOUTH);
      s.mark(0, 23, -6, "lord");
      s.mark(5, 23, 5, "guard");
      s.mark(0, 1, 11, "guard");
   }

   // --- Our own: Noir has no seat in the realm, he wanders. So there is a chair, a laid table and nobody ------------------
   private static void emptySeat(Sketch s, RandomSource random) {
      s.founded = 14;
      for (int y = 1; y <= 12; y++) {
         s.disc(0, y, 0, 14.0, Sketch.AIR);
      }
      s.disc(0, 0, 0, 14.0, of(Blocks.POLISHED_BLACKSTONE_BRICKS));
      s.ring(0, 0, 0, 13.0, 1.0, of(Blocks.GILDED_BLACKSTONE));
      s.ring(0, 0, 0, 7.0, 1.0, of(Blocks.OBSIDIAN));
      Block[] colours = {Blocks.RED_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.GREEN_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS,
         Blocks.BLUE_STAINED_GLASS};
      for (int i = 0; i < 6; i++) { // a stone for each of the other six primordials
         double a = Math.PI * 2.0 * i / 6.0 + Math.PI / 6.0;
         int x = (int)Math.round(Math.cos(a) * 11);
         int z = (int)Math.round(Math.sin(a) * 11);
         int high = 8 + random.nextInt(3);
         for (int y = 1; y <= high; y++) {
            for (int dx = 0; dx <= 1; dx++) {
               for (int dz = 0; dz <= 1; dz++) {
                  s.set(x + dx, y, z + dz, y == 5 || y == 6 ? of(colours[i]) : of(Blocks.OBSIDIAN));
               }
            }
         }
         s.set(x, 4, z, of(Blocks.SHROOMLIGHT));
      }
      // nobody sits here: a blade as tall as a tower, broken and left standing where the battle ended
      BlockState steel = of(Blocks.POLISHED_BASALT);
      s.line(new Vec3(0.5, -3, -0.5), new Vec3(4.5, 17, -2.5), 1.6, 1.3, of(Blocks.POLISHED_DEEPSLATE));
      s.line(new Vec3(-1.2, -3, -0.5), new Vec3(2.9, 14, -2.5), 0.7, 0.5, steel);
      s.line(new Vec3(-8, 1, 5), new Vec3(-1, 1.5, 7), 1.2, 0.6, of(Blocks.POLISHED_DEEPSLATE)); // its tip
      chest(s, 0, 1, -4, Direction.NORTH);
      s.mark(-5, 1, 3, "servant");
      s.mark(0, 1, 6, "servant");
   }
}
