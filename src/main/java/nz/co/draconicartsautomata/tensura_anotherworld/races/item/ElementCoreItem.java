package nz.co.draconicartsautomata.tensura_anotherworld.races.item;

import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Allies;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A core of light or darkness. Used, it lets a little of its element out and is not spent: light mends the user and
 * allies near and burns the undead; darkness hides the user, and what hunted them loses the trail.
 */
public class ElementCoreItem extends Item {
    private static final double REACH = 8;
    private final Affinity element;

    public ElementCoreItem(Properties properties, Affinity element) {
        super(properties);
        this.element = element;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            List<LivingEntity> near = server.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(REACH), LivingEntity::isAlive);
            if (element == Affinity.LIGHT) light(server, player, near);
            else darkness(server, player, near);
            player.getCooldowns().addCooldown(this, RacesConfig.CORE_REST.get() * 20);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private static void light(ServerLevel level, Player player, List<LivingEntity> near) {
        for (LivingEntity e : near) {
            if (e == player || Allies.isAlly(player, e)) {
                e.heal(6);
            } else if (e.getType().is(EntityTypeTags.UNDEAD)) {
                e.igniteForSeconds(8);
                e.hurt(level.damageSources().indirectMagic(player, player), 8);
            }
        }
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 60, 2, 1, 2, 0.1);
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.6F);
    }

    private static void darkness(ServerLevel level, Player player, List<LivingEntity> near) {
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200, 0, false, false, true));
        for (LivingEntity e : near) {
            if (!(e instanceof Mob mob) || mob.getTarget() != player) continue;
            mob.setTarget(null);
            mob.setLastHurtByMob(null);
        }
        level.sendParticles(ParticleTypes.SQUID_INK, player.getX(), player.getY() + 1, player.getZ(), 50, 1, 0.8, 1, 0.05);
        level.playSound(null, player.blockPosition(), SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}
