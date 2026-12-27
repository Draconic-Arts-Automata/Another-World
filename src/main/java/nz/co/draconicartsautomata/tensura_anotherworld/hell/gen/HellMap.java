package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Where the domains lie. Hell is divided into squares of {@link #SQUARE} blocks with one domain somewhere in the middle of
 * each, and the colours are dealt out so that none of the eight squares around holds the same one.
 */
public final class HellMap {
   public static final int SQUARE = 2048;
   private static final int STRAY = 380;
   /** Everything within CORE of the seat is wholly the domain's own, beyond EDGE all is wilds. */
   static final double CORE = 230.0;
   static final double EDGE = 540.0;
   private static final double RAGGED = 46.0;
   /** Half the width of the way to a seat that nothing big may block. */
   private static final double WAY = 4.5;
   static final int OPEN = Integer.MIN_VALUE;
   static final ResourceKey<NormalNoise.NoiseParameters> SHAPE = ResourceKey.create(Registries.NOISE, Hell.id("hell/shape"));
   static final ResourceKey<NormalNoise.NoiseParameters> FRAY = ResourceKey.create(Registries.NOISE, Hell.id("hell/fray"));
   private static final Map<RandomState, HellMap> KNOWN = Collections.synchronizedMap(new WeakHashMap<>());
   private static final Map<Long, HellMap> BY_SEED = new ConcurrentHashMap<>();
   private final NormalNoise shape;
   private final long seed;
   private final ThreadLocal<Spot> last = new ThreadLocal<>();

   /** A domain's place: the block its seat stands on, and the way that leads to it over land. */
   public record Domain(HellRealm realm, int x, int z, double way) {
   }

   /** What a column has to do with the nearest domain. Ragged is the distance to the seat as the domain's uneven edge sees it. */
   record Spot(int x, int z, Domain domain, double away, double ragged, double inside, double path) {
   }

   HellMap(NormalNoise shape) {
      this.shape = shape;
      // the noise is made from the world's seed, so its values stand for the seed wherever only the noise is at hand
      this.seed = Mth.murmurHash3Mixer((int)Math.round(shape.getValue(1021.3, 0.0, 317.7) * 1.0E8)) * 31L
         + Mth.murmurHash3Mixer((int)Math.round(shape.getValue(-613.9, 0.0, 4409.1) * 1.0E8));
   }

   public static HellMap of(RandomState random) {
      return KNOWN.computeIfAbsent(random, r -> new HellMap(r.getOrCreateNoise(SHAPE)));
   }

   /** Searches for a structure only know the world's seed. */
   public static void remember(long seed, RandomState random) {
      BY_SEED.put(seed, of(random));
   }

   static HellMap of(long seed) {
      return BY_SEED.get(seed);
   }

   Domain inSquare(int sx, int sz) {
      long h = this.seed + sx * 341873128712L + sz * 132897987541L;
      int a = Mth.murmurHash3Mixer((int)(h ^ h >>> 32));
      int b = Mth.murmurHash3Mixer(a + 77);
      int c = Mth.murmurHash3Mixer(b + 77);
      int x = sx * SQUARE + SQUARE / 2 + Math.floorMod(a, STRAY * 2 + 1) - STRAY;
      int z = sz * SQUARE + SQUARE / 2 + Math.floorMod(b, STRAY * 2 + 1) - STRAY;
      int number = Math.floorMod(sx + 3 * sz + (int)Math.floorMod(this.seed, (long)HellRealm.LORDS), HellRealm.LORDS);
      return new Domain(HellRealm.lord(number), (x >> 4 << 4) + 8, (z >> 4 << 4) + 8, Math.floorMod(c, 360) * Mth.DEG_TO_RAD);
   }

   ChunkPos chunkInSquare(int sx, int sz) {
      Domain domain = this.inSquare(sx, sz);
      return new ChunkPos(domain.x >> 4, domain.z >> 4);
   }

   public Domain nearest(int x, int z) {
      return this.inSquare(Math.floorDiv(x, SQUARE), Math.floorDiv(z, SQUARE));
   }

   Spot at(int x, int z) {
      Spot known = this.last.get();
      if (known != null && known.x == x && known.z == z) {
         return known;
      }
      Domain domain = this.nearest(x, z);
      double dx = x - domain.x;
      double dz = z - domain.z;
      double away = Math.sqrt(dx * dx + dz * dz);
      Spot spot;
      if (away > EDGE + RAGGED * 2.0) {
         spot = new Spot(x, z, domain, away, away, 0.0, 1000.0);
      } else {
         double ragged = away + RAGGED * this.shape.getValue(x, 0.0, z) * Mth.clamp(away / CORE, 0.0, 1.0);
         double size = domain.realm.size();
         double inside = Mth.smoothstep(Mth.clamp((EDGE * size - ragged) / ((EDGE - CORE) * size), 0.0, 1.0));
         // the way swings a little from side to side and ends at the seat
         double along = dx * Math.cos(domain.way) + dz * Math.sin(domain.way);
         double aside = -dx * Math.sin(domain.way) + dz * Math.cos(domain.way) + 22.0 * Math.sin(along * 0.021) * Mth.clamp((along - 40.0) / 80.0, 0.0, 1.0);
         spot = new Spot(x, z, domain, away, ragged, inside, along < 0.0 ? 1000.0 : Math.abs(aside));
      }
      this.last.set(spot);
      return spot;
   }

   /** Where the mountain over Blanc's domain ends. */
   private static double foot() {
      return EDGE * HellRealm.BLANC.size() - 12.0;
   }

   /** How far outside that mountain a column lies; 0 or less under it, and far away from every other domain too. */
   double beyondVeil(int x, int z) {
      Spot spot = this.at(x, z);
      return spot.domain.realm == HellRealm.BLANC ? spot.ragged - foot() : 10000.0;
   }

   boolean nearVeil(int x, int z, double reach) {
      Spot spot = this.at(x, z);
      return spot.domain.realm == HellRealm.BLANC && spot.away < foot() + RAGGED * 2.0 + reach;
   }

   /** The top block of the mountain that hides Blanc's domain, or OPEN where there is none. */
   int veil(int x, int z) {
      Spot spot = this.at(x, z);
      if (spot.domain.realm != HellRealm.BLANC || spot.ragged >= foot()) {
         return OPEN;
      }
      double up = 1.0 - spot.ragged / foot();
      // shoulders and gullies, but a round enough top to clear the palace
      double gully = Math.abs(this.shape.getValue(x * 2.3, 0.0, z * 2.3)) * 34.0 * Math.min(1.0, up * 5.0) * (1.0 - 0.7 * up);
      double rough = this.shape.getValue(x * 9.0, 0.0, z * 9.0) * 3.0;
      return (int)Math.round(Math.min(250.0, 78.0 + 158.0 * Math.pow(up, 0.62) - gully + rough));
   }

   /** Whether a place under that mountain is meant, or the air above it. */
   boolean underVeil(int x, int y, int z) {
      return y <= this.veil(x, z);
   }

   /** Whether a column belongs to the way that leads to a seat, or lies within so many blocks of it. */
   boolean onWay(int x, int z, double reach) {
      return this.at(x, z).path < WAY + reach;
   }

   /** Whether still water may stand here: in wide, soft-edged patches, and never on the way to the seat. */
   boolean wet(int x, int z, double middle) {
      return !this.onWay(x, z, 0.0) && this.shape.getValue(x * 3.4, 0.0, z * 3.4) > middle;
   }

   /** How far the nearest seat is, in blocks. */
   public double away(int x, int z) {
      return this.at(x, z).away;
   }

   /** 0 in the wilds, 1 well inside a domain. */
   public double inside(int x, int z) {
      return this.at(x, z).inside;
   }
}
