package nz.co.draconicartsautomata.tensura_anotherworld.nation;

import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.Tracking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

/**
 * The Crown of Nations, the pack's last craft: worn on the head it guards like a netherite helmet, never wears out, and
 * its wearer's own subordinates and citizens near them fight harder.
 */
public final class CrownItem extends Item implements Equipable {
    private static final int EVERY = 80, LASTS = 200;

    public CrownItem(Properties properties) {
        super(properties.attributes(guard()));
    }

    /** A netherite helmet's protection. */
    private static ItemAttributeModifiers guard() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tensura_anotherworld", "crown_of_nations");
        return ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR, new AttributeModifier(id, 3, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
                .add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id, 3, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
                .add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(id, 0.1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
                .build();
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.tensura_anotherworld.crown_of_nations.tooltip").withStyle(ChatFormatting.GRAY));
    }

    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % EVERY != 0) return;
        int range = NationExtrasConfig.CROWN_RANGE.get();
        if (range <= 0 || !(player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof CrownItem)) return;
        NationRecord nation = NationData.get(player.server).byOwner(player.getUUID());
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(range))) {
            if (!player.getUUID().equals(Tracking.owner(mob)) && (nation == null || !nation.citizens.containsKey(mob.getUUID()))) continue;
            give(mob, MobEffects.DAMAGE_BOOST, NationExtrasConfig.CROWN_STRENGTH.get());
            give(mob, MobEffects.DAMAGE_RESISTANCE, NationExtrasConfig.CROWN_RESISTANCE.get());
        }
    }

    private static void give(Mob mob, Holder<MobEffect> effect, int level) {
        if (level > 0) mob.addEffect(new MobEffectInstance(effect, LASTS, level - 1, true, false));
    }
}
