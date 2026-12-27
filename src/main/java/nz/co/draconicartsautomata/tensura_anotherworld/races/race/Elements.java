package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.SpiritWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/**
 * An elemental's element, decided by where it first forms and kept on its race (it carries through every evolution
 * of the line and into the fairy it may become). Formed in the Spirit World, it is that region's element: a newly
 * formed elemental arrives somewhere in the Spirit World and takes the element of the land it forms on. Formed
 * elsewhere (an operator setting the race), the land there decides.
 */
public final class Elements {
    private static final String ELEMENT = "tensura_anotherworld:element", PENDING = "tensura_anotherworld:element_pending";
    /** How long an elemental set elsewhere waits to be taken to the Spirit World before its own land decides. */
    private static final int WAIT = 200;

    private Elements() {
    }

    public static Optional<Affinity> of(ManasRaceInstance instance) {
        CompoundTag tag = instance.getTag();
        return tag == null ? Optional.empty() : Affinity.byName(tag.getString(ELEMENT));
    }

    static void onRaceSet(ManasRaceInstance instance, LivingEntity entity) {
        if (of(instance).isPresent() || entity.level().isClientSide()) return;
        instance.getOrCreateTag().putLong(PENDING, entity.level().getGameTime());
    }

    /** Settles a waiting elemental's element (every second, per player). */
    public static void tick(ServerPlayer player) {
        Optional<ManasRaceInstance> race = RaceAPI.getRaceFrom(player).getRace();
        if (race.isEmpty() || !(race.get().getRace() instanceof LineRace line) || line.spec().elementStage == 0) return;
        ManasRaceInstance instance = race.get();
        CompoundTag tag = instance.getOrCreateTag();
        if (!tag.contains(PENDING)) {
            if (of(instance).isEmpty()) tag.putLong(PENDING, player.level().getGameTime());   // set before this mod knew
            return;
        }
        ServerLevel level = player.serverLevel();
        Affinity affinity;
        if (level.dimension() == SpiritWorld.LEVEL) {
            SpiritWorld.formAnywhere(player);              // calls formed() once it is there
            return;
        } else if (level.getGameTime() - tag.getLong(PENDING) >= WAIT) {
            affinity = byLand(level.getBiome(player.blockPosition()), player.blockPosition(), level);
        } else {
            return;
        }
        set(player, instance, affinity);
    }

    /** An elemental waiting to form has: it takes this element. */
    public static void formed(ServerPlayer player, Affinity affinity) {
        RaceAPI.getRaceFrom(player).getRace().filter(Elements::pending).ifPresent(instance -> set(player, instance, affinity));
    }

    /** Gives an elemental its element (and the element's skills of its stage). */
    public static void set(ServerPlayer player, ManasRaceInstance instance, Affinity affinity) {
        CompoundTag tag = instance.getOrCreateTag();
        tag.remove(PENDING);
        tag.putString(ELEMENT, affinity.getSerializedName());
        instance.markDirty();
        instance.getRace().learnIntrinsicSkills(instance, player);
        RaceAPI.getRaceFrom(player).markDirty();
        player.sendSystemMessage(Component.translatable("message.tensura_anotherworld.element", Component.translatable("element.tensura_anotherworld." + affinity.getSerializedName())));
    }

    /** The element of a piece of land: the Spirit World's regions are their own; elsewhere, what the land is like. */
    public static Affinity byLand(Holder<Biome> biome, BlockPos pos, Level level) {
        for (Affinity a : Affinity.values()) if (biome.is(SpiritWorld.region(a))) return a;
        if (level.dimension() == Level.END) return Affinity.SPACE;
        if (level.dimension() == Level.NETHER) return biome.is(Biomes.SOUL_SAND_VALLEY) ? Affinity.DARKNESS : Affinity.FLAME;
        if (biome.is(Biomes.DEEP_DARK) || biome.is(Biomes.DARK_FOREST) || pos.getY() < 0) return Affinity.DARKNESS;
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH) || biome.is(Biomes.SWAMP)
                || biome.is(Biomes.MANGROVE_SWAMP)) return Affinity.WATER;
        if (biome.is(BiomeTags.IS_BADLANDS) || biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_SAVANNA)) return Affinity.FLAME;
        if (biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(Biomes.WINDSWEPT_HILLS) || biome.is(Biomes.WINDSWEPT_GRAVELLY_HILLS) || pos.getY() > 140)
            return Affinity.WIND;
        if (biome.is(Biomes.MEADOW) || biome.is(Biomes.CHERRY_GROVE) || biome.is(Biomes.FLOWER_FOREST) || biome.is(Biomes.SUNFLOWER_PLAINS)
                || biome.is(Biomes.ICE_SPIKES)) return Affinity.LIGHT;
        return Affinity.EARTH;
    }

    /** Whether an elemental is still waiting to form (for the info command). */
    public static boolean pending(ManasRaceInstance instance) {
        CompoundTag tag = instance.getTag();
        return tag != null && tag.contains(PENDING);
    }
}
