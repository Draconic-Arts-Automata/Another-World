package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;

/** The big shapes that stand in Hell's domains: fallen columns, crags, thorn towers, ribs, craters and rot caps. */
public class GrowthFeature extends Feature<GrowthFeature.Growth> {
   private static final int REACH = 15;
   /** Up to this height above its foot a growth keeps off the way to a seat. */
   private static final int HEADROOM = 12;

   public enum Shape implements StringRepresentable {
      SPIRE, COLUMNS, RUBBLE, ROOTS, ARCH, RIBS, CRATER, CAP;

      @Override
      public String getSerializedName() {
         return this.name().toLowerCase(java.util.Locale.ROOT);
      }
   }

   public record Growth(Shape shape, List<BlockState> blocks, Optional<BlockState> tip, int minHeight, int maxHeight, int minWidth, int maxWidth, float lean)
      implements FeatureConfiguration {
      public static final Codec<Growth> CODEC = RecordCodecBuilder.create(i -> i.group(
         StringRepresentable.fromEnum(Shape::values).fieldOf("shape").forGetter(Growth::shape),
         BlockState.CODEC.listOf(1, 8).fieldOf("blocks").forGetter(Growth::blocks),
         BlockState.CODEC.optionalFieldOf("tip").forGetter(Growth::tip),
         Codec.INT.fieldOf("min_height").forGetter(Growth::minHeight),
         Codec.INT.fieldOf("max_height").forGetter(Growth::maxHeight),
         Codec.INT.fieldOf("min_width").forGetter(Growth::minWidth),
         Codec.INT.fieldOf("max_width").forGetter(Growth::maxWidth),
         Codec.FLOAT.optionalFieldOf("lean", 0.0F).forGetter(Growth::lean)
      ).apply(i, Growth::new));
   }

   public GrowthFeature() {
      super(Growth.CODEC);
   }

   /** One placement: where it may write and what it is made of. Way is the map if a way to a seat runs near, or null. */
   private record Site(WorldGenLevel level, BlockPos origin, Growth growth, RandomSource random, List<HellPiece> places, double size, HellMap way) {
      void put(int x, int y, int z, BlockState state, boolean overGround) {
         int dx = x - this.origin.getX();
         int dz = z - this.origin.getZ();
         if (dx < -REACH || dx > REACH || dz < -REACH || dz > REACH || y <= this.level.getMinBuildHeight() + 6 || y >= this.level.getMaxBuildHeight()) {
            return;
         }
         for (HellPiece place : this.places) {
            if (place.covers(x, z)) {
               return;
            }
         }
         if (this.way != null && y < this.origin.getY() + HEADROOM && this.way.onWay(x, z, 0.0)) {
            return;
         }
         BlockPos pos = new BlockPos(x, y, z);
         BlockState here = this.level.getBlockState(pos);
         if (here.is(Blocks.BEDROCK) || !overGround && !here.isAir() && !here.canBeReplaced()) {
            return;
         }
         this.level.setBlock(pos, state, Block.UPDATE_CLIENTS);
      }

      BlockState pick(int x, int y, int z) {
         List<BlockState> all = this.growth.blocks;
         if (all.size() == 1) {
            return all.get(0);
         }
         // patches of three blocks rather than single speckles
         long h = Mth.getSeed(Math.floorDiv(x, 3), Math.floorDiv(y, 4), Math.floorDiv(z, 3));
         return all.get((int)Math.floorMod(h >> 16, (long)all.size()));
      }

      void ball(Vec3 at, double r, BlockState state, boolean overGround) {
         int n = Mth.ceil(r);
         BlockPos c = BlockPos.containing(at);
         for (int x = -n; x <= n; x++) {
            for (int y = -n; y <= n; y++) {
               for (int z = -n; z <= n; z++) {
                  double ex = c.getX() + x + 0.5 - at.x;
                  double ey = c.getY() + y + 0.5 - at.y;
                  double ez = c.getZ() + z + 0.5 - at.z;
                  if (ex * ex + ey * ey + ez * ez <= r * r + 0.2) {
                     this.put(c.getX() + x, c.getY() + y, c.getZ() + z, state, overGround);
                  }
               }
            }
         }
      }

      int height() {
         return Math.max(2, (int)Math.round(this.size * this.random.nextIntBetweenInclusive(this.growth.minHeight, this.growth.maxHeight)));
      }

      int width() {
         return Math.max(1, (int)Math.round(this.size * this.random.nextIntBetweenInclusive(this.growth.minWidth, this.growth.maxWidth)));
      }

      Vec3 middle() {
         return Vec3.atCenterOf(this.origin);
      }

      double turn() {
         return this.random.nextDouble() * Math.PI * 2.0;
      }
   }

   static BlockState along(BlockState state, Vec3 way) {
      if (!state.hasProperty(RotatedPillarBlock.AXIS)) {
         return state;
      }
      return state.setValue(RotatedPillarBlock.AXIS, Direction.getNearest(way.x, way.y, way.z).getAxis());
   }

   /** The lords' places that a growth from here could reach into; chunks finish in any order, so some of them stand already. */
   private static List<HellPiece> placesAround(WorldGenLevel level, BlockPos origin) {
      if (!(level instanceof WorldGenRegion region)) {
         return List.of();
      }
      StructureManager structures = region.getLevel().structureManager().forWorldGenRegion(region);
      Set<HellPiece> places = new HashSet<>();
      for (int x = -REACH; x <= REACH; x += 2 * REACH) {
         for (int z = -REACH; z <= REACH; z += 2 * REACH) {
            for (StructureStart start : structures.startsForStructure(new ChunkPos(origin.offset(x, 0, z)), HellPlace.class::isInstance)) {
               for (StructurePiece piece : start.getPieces()) {
                  if (piece instanceof HellPiece place) {
                     places.add(place);
                  }
               }
            }
         }
      }
      return List.copyOf(places);
   }

   @Override
   public boolean place(FeaturePlaceContext<Growth> context) {
      Growth growth = context.config();
      double size = 1.0;
      HellMap map = HellMap.of(context.level().getLevel().getChunkSource().randomState());
      int x = context.origin().getX();
      int z = context.origin().getZ();
      if (map.onWay(x, z, 4.0)) {
         return false;
      }
      HellRealm realm = HellRealm.of(context.level().getBiome(context.origin()));
      if (realm != null && !realm.wild()) {
         // outwards from a domain's middle they grow smaller and further apart
         double inside = map.inside(x, z);
         // and the seat stands on open ground, to be seen from afar
         double open = Mth.clamp((map.away(x, z) - 48.0) / 60.0, 0.0, 1.0);
         if (context.random().nextDouble() > (0.05 + inside) * open) {
            return false;
         }
         size = 0.3 + 0.7 * inside;
      }
      Site site = new Site(context.level(), context.origin(), growth, context.random(), placesAround(context.level(), context.origin()), size,
         map.onWay(x, z, 2.0 * REACH) ? map : null);
      if (growth.shape != Shape.RUBBLE) {
         BlockPos below = context.origin().below();
         // nothing grows in the rifts or on the rims of the floating isles
         if (context.origin().getY() < 8 || !context.level().getBlockState(below).isSolid() || !context.level().getBlockState(below.below(6)).isSolid()) {
            return false;
         }
      }
      switch (growth.shape) {
         case SPIRE -> spire(site);
         case COLUMNS -> columns(site);
         case RUBBLE -> rubble(site);
         case ROOTS -> roots(site);
         case ARCH -> arch(site);
         case RIBS -> ribs(site);
         case CRATER -> crater(site);
         case CAP -> cap(site);
      }
      return true;
   }

   private static void spire(Site s) {
      int h = s.height();
      double w = s.width() + 0.4;
      double way = s.turn();
      double lean = s.growth.lean * s.random.nextDouble();
      double phase = s.turn();
      for (int y = -8; y <= h; y++) {
         double up = Math.max(0.0, (double)y / h);
         double cx = Math.cos(way) * lean * y;
         double cz = Math.sin(way) * lean * y;
         double r = y < 0 ? w + 1.0 : w * Math.pow(1.0 - up, 0.75);
         int n = Mth.ceil(r + 1.0);
         for (int x = -n; x <= n; x++) {
            for (int z = -n; z <= n; z++) {
               double angle = Math.atan2(z - cz, x - cx);
               // ribs run up the sides, so a spire reads as rock and not as a cone
               double edge = r * (1.0 + 0.22 * Math.sin(angle * 3.0 + phase + y * 0.07) + 0.10 * Math.sin(angle * 7.0 - phase + y * 0.21));
               int px = s.origin.getX() + Mth.floor(cx) + x;
               int pz = s.origin.getZ() + Mth.floor(cz) + z;
               if (x * x + z * z <= edge * edge) {
                  int py = s.origin.getY() + y;
                  boolean top = up > 0.86 && s.growth.tip.isPresent();
                  s.put(px, py, pz, top ? s.growth.tip.get() : s.pick(px, py, pz), false);
               }
            }
         }
      }
   }

   private static void shaft(Site s, Vec3 from, Vec3 way, double length, int width, BlockState state) {
      BlockState laid = along(state, way);
      for (double t = 0.0; t <= length; t += 0.5) {
         BlockPos at = BlockPos.containing(from.add(way.scale(t)));
         // broken ends: the last blocks lose corners
         boolean end = t > length - 1.6;
         for (int a = 0; a <= width; a++) {
            for (int b = 0; b <= width; b++) {
               if (end && (a + b) % 2 == 1) {
                  continue;
               }
               Direction.Axis axis = Direction.getNearest(way.x, way.y, way.z).getAxis();
               BlockPos p = switch (axis) {
                  case Y -> at.offset(a, 0, b);
                  case X -> at.offset(0, a, b);
                  case Z -> at.offset(a, b, 0);
               };
               s.put(p.getX(), p.getY(), p.getZ(), laid, false);
            }
         }
      }
   }

   private static void columns(Site s) {
      int n = 2 + s.random.nextInt(4);
      BlockState state = s.growth.blocks.get(0);
      for (int i = 0; i < n; i++) {
         int x = s.origin.getX() + s.random.nextIntBetweenInclusive(-10, 10);
         int z = s.origin.getZ() + s.random.nextIntBetweenInclusive(-10, 10);
         int y = s.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x, z);
         if (y < 8) {
            continue;
         }
         double turn = s.turn();
         double tilt = s.growth.lean * s.random.nextDouble();
         Vec3 way = new Vec3(Math.cos(turn) * tilt, 1.0, Math.sin(turn) * tilt).normalize();
         int length = s.height();
         if (s.random.nextInt(4) == 0) { // fallen
            way = new Vec3(Math.cos(turn), 0.12, Math.sin(turn)).normalize();
            length = Math.min(length, 12);
         }
         shaft(s, new Vec3(x + 0.5, y - 2, z + 0.5), way, length + 2, s.width(), state);
      }
      if (s.random.nextInt(3) == 0) { // and one that never came down
         double turn = s.turn();
         Vec3 way = new Vec3(Math.cos(turn), s.random.nextDouble() * 1.6 - 0.8, Math.sin(turn)).normalize();
         shaft(s, s.middle().add(0.0, 18.0 + s.random.nextInt(30), 0.0), way, 6 + s.random.nextInt(5), 1, state);
      }
   }

   private static void rubble(Site s) {
      int y0 = s.height();
      int n = 5 + s.random.nextInt(9);
      for (int i = 0; i < n; i++) {
         Vec3 at = new Vec3(s.origin.getX() + s.random.nextIntBetweenInclusive(-13, 13), y0 + s.random.nextIntBetweenInclusive(-14, 14), s.origin.getZ()
            + s.random.nextIntBetweenInclusive(-13, 13));
         BlockState state = s.growth.blocks.get(s.random.nextInt(s.growth.blocks.size()));
         double turn = s.turn();
         Vec3 way = new Vec3(Math.cos(turn), s.random.nextDouble() * 2.0 - 1.0, Math.sin(turn)).normalize();
         if (s.random.nextInt(3) == 0) {
            shaft(s, at, way, 3 + s.random.nextInt(4), 1, state);
         } else {
            shaft(s, at, way, 1 + s.random.nextInt(2), s.random.nextInt(2), state);
         }
      }
   }

   private static void thorn(Site s, Vec3 at, Vec3 way, double length, double thick) {
      BlockState root = s.growth.blocks.get(0);
      Vec3 p = at;
      Vec3 d = way.normalize();
      for (double t = 0.0; t < length; t += 0.6) {
         double left = 1.0 - t / length;
         s.ball(p, thick * left, along(root, d), false);
         d = d.add(0.0, 0.045, 0.0).normalize(); // thorns hook upwards
         p = p.add(d.scale(0.6));
      }
      if (s.growth.tip.isPresent()) {
         BlockPos end = BlockPos.containing(p);
         s.put(end.getX(), end.getY(), end.getZ(), s.growth.tip.get(), false);
      }
   }

   private static void roots(Site s) {
      int h = s.height();
      double w = s.width();
      int strands = 4 + s.random.nextInt(4);
      double start = s.turn();
      double twist = (s.random.nextBoolean() ? 1 : -1) * (0.5 + s.random.nextDouble());
      BlockState root = s.growth.blocks.get(0);
      for (int i = 0; i < strands; i++) {
         double phase = start + Math.PI * 2.0 * i / strands;
         double reach = 0.75 + s.random.nextDouble() * 0.5;
         int top = (int)(h * (0.65 + 0.35 * s.random.nextDouble()));
         double wobble = s.turn();
         Vec3 before = null;
         for (double y = -10.0; y < top; y += 0.7) {
            double up = Math.max(0.0, y) / h;
            double r = (w * (1.0 - 0.55 * up) + 5.0 * Math.pow(1.0 - Math.min(1.0, up * 3.0), 2.0)) * reach + 0.9 * Math.sin(y * 0.23 + wobble);
            double a = phase + twist * up * 3.0;
            Vec3 at = s.middle().add(Math.cos(a) * r, y, Math.sin(a) * r);
            Vec3 way = before == null ? new Vec3(0.0, 1.0, 0.0) : at.subtract(before);
            s.ball(at, 1.55 - 0.9 * y / Math.max(1.0, top), along(root, way), false);
            if (y > 4.0 && s.random.nextInt(9) == 0) {
               thorn(s, at, new Vec3(Math.cos(a), 0.15 - 0.5 * s.random.nextDouble(), Math.sin(a)), 4.0 + s.random.nextDouble() * 6.0, 1.1);
            }
            before = at;
         }
      }
   }

   private static void arch(Site s) {
      double turn = s.turn();
      double h = s.height();
      double span = 6.0 + s.random.nextInt(7);
      double thick = 0.8 + s.random.nextDouble() * s.growth.maxWidth * 0.5;
      BlockState root = s.growth.blocks.get(0);
      Vec3 before = null;
      for (double t = -0.15; t <= 1.0; t += 0.02) {
         double a = Math.PI * 0.82 * t;
         double out = -span + (1.0 - Math.cos(a)) * span;
         Vec3 at = s.middle().add(Math.cos(turn) * out, Math.sin(a) * h, Math.sin(turn) * out);
         Vec3 way = before == null ? new Vec3(0.0, 1.0, 0.0) : at.subtract(before);
         s.ball(at, thick * (1.05 - Math.max(0.0, t)), along(root, way), false);
         before = at;
      }
      if (s.growth.tip.isPresent() && before != null) {
         BlockPos end = BlockPos.containing(before);
         s.put(end.getX(), end.getY() - 1, end.getZ(), s.growth.tip.get(), false);
      }
   }

   private static void ribs(Site s) {
      double turn = s.turn();
      Vec3 along = new Vec3(Math.cos(turn), 0.0, Math.sin(turn));
      Vec3 side = new Vec3(-along.z, 0.0, along.x);
      int pairs = 5;
      int h = s.height();
      BlockState bone = s.growth.blocks.get(0);
      for (int i = 0; i < pairs; i++) {
         double size = 1.0 - 0.13 * Math.abs(i - 1);
         Vec3 root = s.middle().add(along.scale((i - pairs / 2) * 4.5));
         for (int dir = -1; dir <= 1; dir += 2) {
            Vec3 before = null;
            double broken = s.random.nextInt(4) == 0 ? 0.5 : 1.0;
            for (double t = 0.0; t <= broken; t += 0.03) {
               double a = Math.PI * 0.95 * t;
               Vec3 at = root.add(side.scale(dir * Math.sin(a) * h * 0.62 * size)).add(0.0, (1.0 - Math.cos(a)) * 0.5 * h * size - 2.0, 0.0);
               Vec3 way = before == null ? side : at.subtract(before);
               s.ball(at, t < 0.6 ? 0.8 : 0.5, along(bone, way), false);
               before = at;
            }
         }
      }
   }

   private static void crater(Site s) {
      int r = s.width();
      double deep = s.height();
      for (int x = -r; x <= r; x++) {
         for (int z = -r; z <= r; z++) {
            double d = Math.sqrt(x * x + z * z) / r;
            if (d > 1.0) {
               continue;
            }
            int px = s.origin.getX() + x;
            int pz = s.origin.getZ() + z;
            int top = s.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, px, pz);
            int floor = s.origin.getY() - (int)Math.round(deep * (1.0 - d * d));
            if (top < floor - 2 || top > s.origin.getY() + 14) {
               continue;
            }
            for (int y = top + 1; y > floor; y--) {
               s.put(px, y, pz, Blocks.AIR.defaultBlockState(), true);
            }
            BlockState lining = d < 0.35 && s.random.nextInt(3) > 0 ? s.growth.blocks.get(0) : s.growth.blocks.get(d < 0.7 ? 1 : s.growth.blocks.size() - 1);
            s.put(px, floor, pz, lining, true);
            s.put(px, floor - 1, pz, s.growth.blocks.get(1), true);
         }
      }
   }

   private static void cap(Site s) {
      int h = s.height();
      int w = Math.min(s.width(), 3 + h / 3);
      double way = s.turn();
      double lean = s.growth.lean * s.random.nextDouble();
      BlockState stem = s.growth.blocks.get(0);
      BlockState cap = s.growth.tip.orElse(stem);
      double thick = h > 16 ? 1.5 : 0.8;
      for (double y = -3.0; y <= h; y += 0.6) {
         double bend = lean * y * y / h;
         s.ball(s.middle().add(Math.cos(way) * bend, y, Math.sin(way) * bend), thick * (1.25 - 0.5 * Math.max(0.0, y) / h), stem, false);
      }
      double cx = s.origin.getX() + 0.5 + Math.cos(way) * lean * h;
      double cz = s.origin.getZ() + 0.5 + Math.sin(way) * lean * h;
      int high = 2 + w / 2;
      for (int x = -w - 1; x <= w + 1; x++) {
         for (int z = -w - 1; z <= w + 1; z++) {
            double d = Math.sqrt(x * x + z * z) / (w + 0.3);
            if (d > 1.0) {
               continue;
            }
            int up = (int)Math.round(high * Math.sqrt(1.0 - d * d));
            int low = d > 0.72 ? up - 2 - (d > 0.9 ? s.random.nextInt(3) : 0) : up - 1; // the rim droops
            for (int y = low; y <= up; y++) {
               s.put(Mth.floor(cx) + x, s.origin.getY() + h + y - 1, Mth.floor(cz) + z, cap, false);
            }
         }
      }
   }
}
