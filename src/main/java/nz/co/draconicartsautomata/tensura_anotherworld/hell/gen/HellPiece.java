package nz.co.draconicartsautomata.tensura_anotherworld.hell.gen;

import io.github.manasmods.tensura.entity.monster.ArchDaemonEntity;
import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import nz.co.draconicartsautomata.tensura_anotherworld.hell.Hell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HellPiece extends StructurePiece {
   private static final Logger LOG = LoggerFactory.getLogger(HellPiece.class);
   /** A building is drawn once and then used by every chunk it touches. */
   private static final Map<Long, Sketch> DRAWN = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<Long, Sketch> eldest) {
         return this.size() > 12;
      }
   });
   /** How wide the bank is that leads from a building's floor down or up to the land around it. */
   private static final int BANK = 10;
   private final HellPlace.Kind kind;
   private final long seed;
   private final BlockPos middle;

   HellPiece(HellPlace.Kind kind, long seed, BlockPos middle) {
      super(HellGen.PIECE.get(), 0, box(kind, middle));
      this.kind = kind;
      this.seed = seed;
      this.middle = middle;
   }

   public HellPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
      super(HellGen.PIECE.get(), tag);
      this.kind = HellPlace.Kind.valueOf(tag.getString("Kind"));
      this.seed = tag.getLong("Seed");
      this.middle = BlockPos.of(tag.getLong("Middle"));
   }

   /** Whether the building itself stands over this column, so that nothing else may grow there. */
   boolean covers(int x, int z) {
      int dx = x - this.middle.getX();
      int dz = z - this.middle.getZ();
      int r = HellPlaces.reach(this.kind);
      return dx * dx + dz * dz <= r * r;
   }

   private static BoundingBox box(HellPlace.Kind kind, BlockPos middle) {
      int r = HellPlaces.reach(kind) + BANK;
      return new BoundingBox(middle.getX() - r, middle.getY() - 24, middle.getZ() - r, middle.getX() + r, Math.min(255, middle.getY() + HellPlaces.top(kind)),
         middle.getZ() + r);
   }

   @Override
   protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
      tag.putString("Kind", this.kind.name());
      tag.putLong("Seed", this.seed);
      tag.putLong("Middle", this.middle.asLong());
   }

   @Override
   public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBox, ChunkPos chunk,
      BlockPos pivot) {
      Sketch sketch = DRAWN.computeIfAbsent(this.seed, s -> HellPlaces.draw(this.kind, RandomSource.create(s)));
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      sketch.blocks.long2ObjectEntrySet().fastForEach(e -> {
         long at = e.getLongKey();
         int x = BlockPos.getX(at);
         int y = BlockPos.getY(at);
         int z = BlockPos.getZ(at);
         pos.set(this.middle.getX() + x, this.middle.getY() + y, this.middle.getZ() + z);
         if (!chunkBox.isInside(pos) || pos.getY() >= level.getMaxBuildHeight()) {
            return;
         }
         BlockState state = e.getValue();
         level.setBlock(pos, state, Block.UPDATE_CLIENTS);
         Block block = state.getBlock();
         if (block instanceof CrossCollisionBlock || block instanceof WallBlock || block instanceof StairBlock || !state.getFluidState().isEmpty()) {
            level.getChunk(pos).markPosForPostprocessing(pos.immutable());
         }
         if (y == 0 && x * x + z * z <= sketch.founded * sketch.founded && !state.isAir()) {
            foundation(level, pos.immutable(), state);
         }
      });
      if (sketch.founded > 0) {
         this.bank(level, sketch, chunkBox);
      }
      for (Sketch.Mark mark : sketch.marks) {
         BlockPos at = this.middle.offset(mark.at());
         if (chunkBox.isInside(at)) {
            this.settle(level, at, mark.what(), random);
         }
      }
   }

   /** Slopes the land one block a step towards the floor's edge, so that every building can be walked into. */
   private void bank(WorldGenLevel level, Sketch sketch, BoundingBox chunkBox) {
      int wide = sketch.founded + BANK;
      for (int x = Math.max(-wide, chunkBox.minX() - this.middle.getX()); x <= Math.min(wide, chunkBox.maxX() - this.middle.getX()); x++) {
         for (int z = Math.max(-wide, chunkBox.minZ() - this.middle.getZ()); z <= Math.min(wide, chunkBox.maxZ() - this.middle.getZ()); z++) {
            int step = Mth.ceil(Math.sqrt(x * x + z * z) - sketch.founded);
            if (step < 1 || step > BANK || sketch.get(x, 0, z) != null || sketch.get(x, 1, z) != null) {
               continue;
            }
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(this.middle.getX() + x, 0, this.middle.getZ() + z);
            // this map still shows the bare land, without what grew on it since
            int land = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ()) - 1;
            BlockState top = level.getBlockState(pos.setY(land));
            if (top.isAir() || !top.getFluidState().isEmpty() || top.hasBlockEntity()) {
               continue;
            }
            for (int y = land + 1; y <= this.middle.getY() - step && level.getBlockState(pos.setY(y)).canBeReplaced(); y++) {
               level.setBlock(pos, top, Block.UPDATE_CLIENTS);
            }
            int cut = this.middle.getY() + step;
            if (land > cut && level.getBlockState(pos.setY(land + 1)).canBeReplaced()) {
               for (int y = land + 1; y > cut; y--) {
                  level.setBlock(pos.setY(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
               }
               level.setBlock(pos.setY(cut), top, Block.UPDATE_CLIENTS);
            }
         }
      }
   }

   private static void foundation(WorldGenLevel level, BlockPos floor, BlockState state) {
      BlockPos.MutableBlockPos pos = floor.mutable();
      for (int i = 0; i < 20; i++) {
         pos.move(Direction.DOWN);
         BlockState here = level.getBlockState(pos);
         if (!here.isAir() && !here.canBeReplaced()) {
            return;
         }
         level.setBlock(pos, state, Block.UPDATE_CLIENTS);
      }
   }

   private void settle(WorldGenLevel level, BlockPos at, String what, RandomSource random) {
      switch (what) {
         case "chest" -> RandomizableContainer.setBlockEntityLootTable(level, random, at,
            ResourceKey.create(Registries.LOOT_TABLE, Hell.id("chests/hell/" + this.kind.getSerializedName())));
         case "lord" -> {
            ArchDaemonEntity lord = (ArchDaemonEntity)this.stand(level, at, MonsterEntityTypes.ARCH_DAEMON.get());
            if (lord != null) {
               ofLine(lord, this.kind.line);
               level.addFreshEntityWithPassengers(lord);
            }
         }
         case "guard", "servant" -> {
            Mob mob = this.stand(level, at, what.equals("guard") ? MonsterEntityTypes.GREATER_DAEMON.get() : MonsterEntityTypes.LESSER_DAEMON.get());
            if (mob != null) {
               level.addFreshEntityWithPassengers(mob);
            }
         }
         default -> throw new IllegalStateException(what);
      }
   }

   private Mob stand(WorldGenLevel level, BlockPos at, EntityType<? extends Mob> type) {
      Mob mob = type.create(level.getLevel());
      if (mob != null) {
         mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
         mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
         mob.setPersistenceRequired();
      }
      return mob;
   }

   /** Tensura rolls a daemon's line together with all its looks, so roll again until the line is the one that rules here. */
   private static void ofLine(ArchDaemonEntity lord, int line) {
      try {
         Method roll = ArchDaemonEntity.class.getDeclaredMethod("applyRandomVariant");
         roll.setAccessible(true);
         for (int i = 0; i < 200 && lord.getVariant().getId() != line; i++) {
            roll.invoke(lord);
         }
      } catch (ReflectiveOperationException e) {
         LOG.warn("Tensura changed how it dresses arch daemons; only the line is set", e);
      }
      lord.setVariant(line);
   }
}
