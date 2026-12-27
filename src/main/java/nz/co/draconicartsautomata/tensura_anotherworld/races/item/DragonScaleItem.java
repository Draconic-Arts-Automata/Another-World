package nz.co.draconicartsautomata.tensura_anotherworld.races.item;

import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonFavour;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonKind;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A True Dragon's scale: those it favours call it with it. */
public class DragonScaleItem extends Item {
    private final DragonKind kind;

    public DragonScaleItem(Properties properties, DragonKind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p && !DragonFavour.call(p, kind)) p.getCooldowns().addCooldown(this, 20);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}
