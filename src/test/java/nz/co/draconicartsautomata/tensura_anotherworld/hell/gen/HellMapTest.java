package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import java.util.EnumSet;
import java.util.Set;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where the domains lie: rare, far apart, each with a border zone, and Blanc's out of sight. */
class HellMapTest {
   private static HellMap map(long seed) {
      return new HellMap(NormalNoise.create(new XoroshiroRandomSource(seed), -7, 1.0, 0.8, 0.5));
   }

   @Test
   void domainsLieFarApartAndNeighboursDiffer() {
      for (long seed = 0; seed < 20; seed++) {
         HellMap map = map(seed);
         Set<HellRealm> met = EnumSet.noneOf(HellRealm.class);
         for (int x = -4; x < 4; x++) {
            for (int z = -4; z < 4; z++) {
               HellMap.Domain here = map.inSquare(x, z);
               met.add(here.realm());
               assertTrue(!here.realm().wild() && here.realm() != HellRealm.DUNES);
               for (int[] next : new int[][]{{1, 0}, {0, 1}, {1, 1}, {1, -1}}) {
                  HellMap.Domain other = map.inSquare(x + next[0], z + next[1]);
                  assertNotEquals(here.realm(), other.realm());
                  assertTrue(Math.hypot(here.x() - other.x(), here.z() - other.z()) > 2.0 * HellMap.EDGE + 100.0);
               }
            }
         }
         assertEquals(HellRealm.LORDS, met.size());
      }
   }

   @Test
   void aDomainFadesFromItsSeatIntoTheWilds() {
      HellMap map = map(7);
      for (int x = 0; x < 6; x++) {
         HellMap.Domain domain = map.inSquare(x, 0);
         assertEquals(1.0, map.inside(domain.x(), domain.z()));
         assertEquals(0.0, map.inside(domain.x() + 700, domain.z()));
         double before = 1.0;
         for (int away = 0; away <= 700; away += 4) {
            double inside = map.inside(domain.x() + away, domain.z());
            assertTrue(Math.abs(before - inside) < 0.12, "a sudden edge " + away + " blocks out");
            before = inside;
         }
      }
   }

   @Test
   void aMountainHidesAllOfBlancsDomainAndNothingElse() {
      HellMap map = map(11);
      for (int square = 0; square < 6; square++) {
         HellMap.Domain domain = map.inSquare(square, 0);
         boolean blanc = domain.realm() == HellRealm.BLANC;
         for (int dx = -700; dx <= 700; dx += 14) {
            for (int dz = -700; dz <= 700; dz += 14) {
               int x = domain.x() + dx;
               int z = domain.z() + dz;
               int top = map.veil(x, z);
               if (!blanc) {
                  assertEquals(HellMap.OPEN, top);
               } else if (map.inside(x, z) > 0.1) {
                  assertTrue(top > 60 && top <= 250, "open at " + dx + " " + dz);
               }
            }
         }
         if (blanc) { // the palace reaches 110 blocks above its meadow
            for (int dx = -40; dx <= 40; dx += 8) {
               assertTrue(map.veil(domain.x() + dx, domain.z()) > 205);
            }
         }
      }
   }
}
