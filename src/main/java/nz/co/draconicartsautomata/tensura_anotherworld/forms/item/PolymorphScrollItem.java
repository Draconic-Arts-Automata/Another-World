package nz.co.draconicartsautomata.tensura_anotherworld.forms.item;

import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.Polymorph;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/** Scroll of Polymorph: read it at a creature (or into the air, at yourself) to turn it into something small for a minute. */
public class PolymorphScrollItem extends Item {
    public PolymorphScrollItem(Properties properties) {
        super(properties);
    }

    /**
     * Read at a creature. An event rather than {@code interactLivingEntity}, which runs only if the creature doesn't take
     * the click itself - and Tensura's creatures do (naming, taming).
     */
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof PolymorphScrollItem scroll) || !(event.getTarget() instanceof LivingEntity target)) return;
        Player player = event.getEntity();
        // the click is the scroll's even while it cools down, so it never falls through to naming or taming
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
        if (player.level().isClientSide || player.getCooldowns().isOnCooldown(scroll) || !Polymorph.polymorph(target, Polymorph.SCROLL_SECONDS)) return;
        stack.consume(1, player);
        player.getCooldowns().addCooldown(scroll, 20);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!Polymorph.polymorph(player, Polymorph.SCROLL_SECONDS)) return InteractionResultHolder.pass(stack);
        stack.consume(1, player);
        player.getCooldowns().addCooldown(this, 20);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.tensura_anotherworld.scroll_of_polymorph.desc").withStyle(ChatFormatting.GRAY));
    }
}
