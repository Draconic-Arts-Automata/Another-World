package nz.co.draconicartsautomata.tensura_anotherworld.hell.world;

import com.mojang.serialization.Codec;
import io.github.manasmods.tensura.entity.monster.ArchDaemonEntity;
import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import io.github.manasmods.tensura.registry.entity.TensuraEntityTypes;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Supplier;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.gen.HellMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Which daemons live where. Lesser ones roam the wilds, greater ones hold the borders of the domains, arch daemons only
 * keep close to a Primordial's seat, and all of them wear the colour of the domain they were born in. In the wilds they
 * belong to nobody, except for a rare black one: Noir's kind has no domain and wanders.
 */
public final class HellDaemons {
   private static final Logger LOG = LoggerFactory.getLogger(HellDaemons.class);
   /** Tensura's number of the black line. */
   public static final int BLACK = 2;
   /** The colour of a daemon that belongs to no line. */
   public static final int NONE = -1;
   /** From here on the ground is a domain's, or the way to it. */
   private static final double BORDER = 0.08;
   /** How far from the seat an arch daemon may appear. */
   private static final double COURT = 170.0;
   private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, "tensura_anotherworld");
   /** The line of a daemon born in Hell. Players' games need it too, for the colour of its hide. */
   public static final Supplier<AttachmentType<Integer>> LINE = ATTACHMENTS.register("daemon_line",
      () -> AttachmentType.builder(() -> NONE).serialize(Codec.INT).sync(ByteBufCodecs.VAR_INT).build());

   private HellDaemons() {
   }

   public static void register(IEventBus modBus) {
      ATTACHMENTS.register(modBus);
      NeoForge.EVENT_BUS.addListener(HellDaemons::onPosition);
      NeoForge.EVENT_BUS.addListener(HellDaemons::onJoin);
   }

   private static boolean isDaemon(EntityType<?> type) {
      return type == MonsterEntityTypes.LESSER_DAEMON.get() || type == MonsterEntityTypes.GREATER_DAEMON.get() || type == MonsterEntityTypes.ARCH_DAEMON.get();
   }

   private static void onPosition(MobSpawnEvent.PositionCheck event) {
      Mob mob = event.getEntity();
      if (event.getSpawnType() != MobSpawnType.NATURAL || !isDaemon(mob.getType())) {
         return;
      }
      ServerLevel level = event.getLevel().getLevel();
      if (level.dimension() != Hell.DIMENSION || isOff(mob.getType())) {
         return;
      }
      // Tensura's own odds are made for daylight elsewhere and leave their home nearly empty
      double chance = chance(mob.getType(), HellMap.of(level.getChunkSource().randomState()), (int)event.getX(), (int)event.getZ());
      boolean comes = level.random.nextDouble() < chance && mob.checkSpawnObstruction(level);
      event.setResult(comes ? MobSpawnEvent.PositionCheck.Result.SUCCEED : MobSpawnEvent.PositionCheck.Result.FAIL);
   }

   /** Whether Tensura's settings switch the natural coming of this kind off. */
   private static boolean isOff(EntityType<?> type) {
      var odds = TensuraEntityTypes.CONFIG.SpawnChance;
      List<Integer> one = type == MonsterEntityTypes.LESSER_DAEMON.get() ? odds.lesserDaemon : type == MonsterEntityTypes.GREATER_DAEMON.get() ? odds.greaterDaemon : odds.archDaemon;
      return !one.isEmpty() && one.getFirst() <= 0;
   }

   /** The closer to a seat, the higher the rank. */
   private static double chance(EntityType<?> type, HellMap map, int x, int z) {
      double inside = map.inside(x, z);
      if (type == MonsterEntityTypes.LESSER_DAEMON.get()) {
         return inside < BORDER ? 0.35 : 0.35 * Math.max(0.12, 0.8 - inside);
      }
      if (type == MonsterEntityTypes.GREATER_DAEMON.get()) {
         return inside < BORDER ? 0.0 : 0.3;
      }
      return inside < BORDER ? 0.02 : map.away(x, z) < COURT ? 0.25 : 0.0;
   }

   private static void onJoin(EntityJoinLevelEvent event) {
      if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Hell.DIMENSION || !isDaemon(event.getEntity().getType())
         || !(event.getEntity() instanceof Mob mob) || mob.hasData(LINE.get())) {
         return;
      }
      if (mob.getSpawnType() != MobSpawnType.NATURAL && mob.getSpawnType() != MobSpawnType.STRUCTURE) {
         return; // called, tamed or hatched ones keep the looks they came with
      }
      int line = lineAt(mob, HellMap.of(level.getChunkSource().randomState()), level.random);
      mob.setData(LINE.get(), line);
      if (line != NONE && mob instanceof ArchDaemonEntity arch && arch.getVariant().getId() != line) {
         dress(arch, line);
      }
   }

   private static int lineAt(Mob mob, HellMap map, RandomSource random) {
      if (map.inside(mob.getBlockX(), mob.getBlockZ()) >= BORDER) {
         return map.nearest(mob.getBlockX(), mob.getBlockZ()).realm().line;
      }
      // a noble daemon out in the wilds can only be one of Noir's
      return mob instanceof ArchDaemonEntity || random.nextInt(14) == 0 ? BLACK : NONE;
   }

   /** Tensura rolls an arch daemon's line together with all its looks, so roll again until the line is the wanted one. */
   public static void dress(ArchDaemonEntity arch, int line) {
      try {
         Method roll = ArchDaemonEntity.class.getDeclaredMethod("applyRandomVariant");
         roll.setAccessible(true);
         for (int i = 0; i < 200 && arch.getVariant().getId() != line; i++) {
            roll.invoke(arch);
         }
      } catch (ReflectiveOperationException e) {
         LOG.warn("Tensura changed how it dresses arch daemons; only the line is set", e);
      }
      arch.setVariant(line);
   }
}
