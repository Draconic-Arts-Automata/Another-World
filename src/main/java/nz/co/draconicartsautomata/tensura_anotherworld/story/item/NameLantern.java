package nz.co.draconicartsautomata.tensura_anotherworld.story.item;

import java.util.List;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import nz.co.draconicartsautomata.tensura_anotherworld.story.core.Script;
import nz.co.draconicartsautomata.tensura_anotherworld.story.world.Duel;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** The Lantern of Names. Lit at night it calls Avarel; once the story is told, whoever carries it in hand heals their people. */
public final class NameLantern extends Item {
    private static final int EVERY = 60;
    private static final double RANGE = 16.0;

    public NameLantern(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            Duel.light(p);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.tensura_anotherworld.name_lantern.tooltip").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.tensura_anotherworld.name_lantern.tooltip.use").withStyle(ChatFormatting.GOLD));
    }

    /** Every tick of a player: the lantern's warmth for followers and citizens, once the names are home. */
    public static void warm(ServerPlayer player) {
        if (player.tickCount % EVERY != 0 || !(player.getMainHandItem().getItem() instanceof NameLantern || player.getOffhandItem().getItem() instanceof NameLantern)) {
            return;
        }
        Script script = Story.script();
        if (script.index(player.getData(Story.STATE).beat) <= script.index("ending")) {
            return;
        }
        NationRecord nation = NationData.get(player.server).byOwner(player.getUUID());
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RANGE))) {
            if (player.getUUID().equals(Tracking.owner(mob)) || nation != null && nation.citizens.containsKey(mob.getUUID())) {
                mob.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, true, true));
            }
        }
    }
}
