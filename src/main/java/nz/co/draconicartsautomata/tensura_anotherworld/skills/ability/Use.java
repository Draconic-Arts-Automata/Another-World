package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.registry.sound.TensuraSoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** One use of an {@link Ability}: who, with which skill instance and mode, and the helpers abilities share. */
public record Use(LivingEntity user, ManasSkillInstance instance, int mode) {
    public ServerLevel level() {
        return (ServerLevel) user.level();
    }

    /**
     * The living creature the user looks at within {@code range} blocks, if any - stopped by walls, never a dying one
     * (Tensura's own targeting picks corpses in their death animation).
     */
    /** Why each creature's last ability failed (what /skills use reports; a player is told on the action bar). */
    private static final Map<UUID, String> FAILED = new ConcurrentHashMap<>();

    /** The reason {@code who}'s last ability failed, and forgets it; null if it didn't. */
    public static @Nullable String takeFailure(UUID who) {
        return FAILED.remove(who);
    }

    public @Nullable LivingEntity target(double range) {
        Vec3 from = user.getEyePosition(), to = from.add(user.getViewVector(1.0F).scale(range));
        Vec3 wall = user.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, user)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(user.level(), user, from, wall, new AABB(from, wall).inflate(1),
                e -> e instanceof LivingEntity l && l.isAlive() && e != user && !e.isSpectator(), 0.3F);
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    /** A damage source of {@code type} that Tensura knows came from this skill (resistances, analysis, kill credit). */
    public DamageSource source(ResourceKey<DamageType> type) {
        return ((TensuraSkill) instance.getSkill()).createSource(instance, user, type, mode);
    }

    /** Action-bar message to a player user. */
    public void tell(String key, Object... args) {
        if (user instanceof Player player) player.displayClientMessage(Component.translatable(key, args), true);
    }

    public void sound(SoundEvent sound, float pitch) {
        level().playSound(null, user.getX(), user.getY(), user.getZ(), sound, TensuraSkill.ABILITY_SOUND, 1.0F, pitch);
    }

    public void cast() {
        sound(TensuraSoundEvents.GENERIC_CAST.get(), 1.0F);
    }

    public void fail(String key, Object... args) {
        FAILED.put(user.getUUID(), key);
        tell(key, args);
        sound(TensuraSoundEvents.GENERIC_CAST_FAIL.get(), 1.0F);
    }
}
