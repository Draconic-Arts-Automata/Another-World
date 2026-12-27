package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.util.SubordinateHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Moving through space and time, and sensing across it. Tensura's spatial blockade stops all of it. */
public final class Spacetime {
    private Spacetime() {
    }

    static boolean blocked(Use use) {
        if (!SkillUtils.shouldCancelTeleportation(use.user())) return false;
        use.fail("tensura_anotherworld.spacetime.blocked");
        return true;
    }

    static void arrive(Use use, ServerLevel level, Vec3 to) {
        LivingEntity u = use.user();
        use.level().sendParticles(ParticleTypes.REVERSE_PORTAL, u.getX(), u.getY() + 1, u.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
        u.teleportTo(level, to.x, to.y, to.z, Set.of(), u.getYRot(), u.getXRot());
        u.resetFallDistance();
        level.sendParticles(ParticleTypes.PORTAL, to.x, to.y + 1, to.z, 40, 0.4, 0.8, 0.4, 0.05);
        use.cast();
    }

    /** A place to stand near {@code x, z} in {@code level}: two blocks of air over something solid, nearest {@code nearY}. */
    static @Nullable Vec3 safeSpot(ServerLevel level, int x, int nearY, int z) {
        int min = level.getMinBuildHeight() + 1, max = level.getMinBuildHeight() + level.getLogicalHeight() - 2;
        for (int d = 0; d < max - min; d++) {
            for (int y : new int[]{nearY + d, nearY - d}) {
                if (y < min || y > max) continue;
                BlockPos p = new BlockPos(x, y, z);
                if (level.getBlockState(p.below()).isSolid() && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()) {
                    return Vec3.atBottomCenterOf(p);
                }
            }
        }
        return null;
    }

    static @Nullable ServerLevel level(MinecraftServer server, String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, rl));
    }

    /**
     * Instant Motion: given the coordinates, the user is there at once - any place, any world. Sneak to fix the
     * coordinates of where the user stands; use to go there.
     */
    public static Ability instantMotion(double magicules, int cooldown) {
        return new Strikes.Simple("instant_motion", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            CompoundTag tag = use.instance().getOrCreateTag();
            if (u.isShiftKeyDown()) {
                tag.putString("MotionDim", u.level().dimension().location().toString());
                tag.putDouble("MotionX", u.getX());
                tag.putDouble("MotionY", u.getY());
                tag.putDouble("MotionZ", u.getZ());
                use.instance().markDirty();
                use.tell("tensura_anotherworld.spacetime.fixed", (int) u.getX(), (int) u.getY(), (int) u.getZ());
                return false;                                       // no cost, no cooldown for fixing coordinates
            }
            ServerLevel level = tag.contains("MotionDim") ? level(use.level().getServer(), tag.getString("MotionDim")) : null;
            if (level == null) {
                use.fail("tensura_anotherworld.spacetime.no_coordinates");
                return false;
            }
            if (blocked(use)) return false;
            arrive(use, level, new Vec3(tag.getDouble("MotionX"), tag.getDouble("MotionY"), tag.getDouble("MotionZ")));
            return true;
        });
    }

    /**
     * Spacetime Leap: across the wall between worlds to the same coordinates in another world (the nearest safe
     * footing). Sneak to choose the world (cycles through every world the server has).
     */
    public static Ability spacetimeLeap(double magicules, int cooldown) {
        return new Strikes.Simple("spacetime_leap", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            MinecraftServer server = use.level().getServer();
            List<ResourceKey<Level>> worlds = new ArrayList<>(server.levelKeys());
            worlds.sort(Comparator.comparing(k -> k.location().toString()));
            CompoundTag tag = use.instance().getOrCreateTag();
            if (u.isShiftKeyDown()) {
                int i = (worlds.indexOf(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.contains("LeapTo") ? tag.getString("LeapTo") : "minecraft:overworld"))) + 1) % worlds.size();
                tag.putString("LeapTo", worlds.get(i).location().toString());
                use.instance().markDirty();
                use.tell("tensura_anotherworld.spacetime.world", worlds.get(i).location().toString());
                return false;
            }
            ServerLevel to = level(server, tag.contains("LeapTo") ? tag.getString("LeapTo") : "minecraft:overworld");
            if (to == null || to == u.level()) {
                use.fail("tensura_anotherworld.spacetime.same_world");
                return false;
            }
            if (SkillUtils.shouldCancelDimensionTravel(u) || blocked(use)) return false;
            Vec3 spot = safeSpot(to, u.getBlockX(), Math.max(to.getMinBuildHeight() + 1, Math.min(u.getBlockY(), to.getMinBuildHeight() + to.getLogicalHeight() - 2)), u.getBlockZ());
            if (spot == null) {
                use.fail("tensura_anotherworld.spacetime.no_footing");
                return false;
            }
            arrive(use, to, spot);
            return true;
        });
    }

    /**
     * Spacetime Connection: a being once designated can be found and reached however far, in any world. Sneak while
     * looking at a creature to designate it; use to go to it.
     */
    public static Ability spacetimeConnection(double magicules, int cooldown, double range) {
        return new Strikes.Simple("spacetime_connection", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            CompoundTag tag = use.instance().getOrCreateTag();
            if (u.isShiftKeyDown()) {
                LivingEntity target = use.target(range);
                if (target == null) {
                    use.fail("tensura_anotherworld.ability.no_target");
                    return false;
                }
                tag.putUUID("Designated", target.getUUID());
                use.instance().markDirty();
                use.tell("tensura_anotherworld.spacetime.designated", target.getDisplayName());
                return false;
            }
            if (!tag.hasUUID("Designated")) {
                use.fail("tensura_anotherworld.spacetime.none_designated");
                return false;
            }
            Entity found = find(use.level().getServer(), tag.getUUID("Designated"));
            if (found == null) {
                use.fail("tensura_anotherworld.spacetime.not_found");
                return false;
            }
            if (blocked(use)) return false;
            arrive(use, (ServerLevel) found.level(), found.position().add(1, 0, 0));
            return true;
        });
    }

    static @Nullable Entity find(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity e = level.getEntity(id);
            if (e != null && e.isAlive()) return e;
        }
        return null;
    }

    /**
     * Ultra Sense: the user knows where everyone of their soul lineage (their subordinates) is, at any distance and
     * across worlds - the nearest {@code shown} are listed.
     */
    public static Ability ultraSense(double magicules, int cooldown, int shown) {
        return new Strikes.Simple("ultra_sense", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            List<LivingEntity> lineage = new ArrayList<>();
            for (ServerLevel level : use.level().getServer().getAllLevels()) {
                for (Entity e : level.getAllEntities()) {
                    if (e instanceof LivingEntity l && l != u && SubordinateHelper.isSubordinate(u, l)) lineage.add(l);
                }
            }
            if (!(u instanceof Player player)) return true;
            if (lineage.isEmpty()) {
                player.displayClientMessage(Component.translatable("tensura_anotherworld.sense.none"), false);
                return true;
            }
            lineage.sort(Comparator.comparingDouble(l -> l.level() == u.level() ? l.distanceToSqr(u) : Double.MAX_VALUE));
            for (LivingEntity l : lineage.subList(0, Math.min(shown, lineage.size()))) {
                player.displayClientMessage(Component.translatable("tensura_anotherworld.sense.entry", l.getDisplayName(), l.getBlockX(), l.getBlockY(), l.getBlockZ(),
                        l.level().dimension().location().toString()), false);
            }
            use.cast();
            return true;
        });
    }
}
