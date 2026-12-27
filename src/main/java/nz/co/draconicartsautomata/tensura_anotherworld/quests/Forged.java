package nz.co.draconicartsautomata.tensura_anotherworld.quests;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What a player carries from Toolforge's forge, read from the items' saved data so that Toolforge stays optional: a
 * material ingot gives {@code <material's namespace>:forged/<material>} (a pack names its own materials and so its own
 * advancements), a part refined or a module honed gives {@code tensura_anotherworld:forge/refined}.
 */
final class Forged {
    private static final ResourceLocation INGOT = toolforge("ingot"), MATERIAL = toolforge("part_material"),
            REFINEMENT = toolforge("part_refinement"), PARTS = toolforge("tool_parts"),
            MODULES = toolforge("modules");

    private Forged() {
    }

    static void look(ServerPlayer player) {
        if (!BuiltInRegistries.ITEM.containsKey(INGOT)) return;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            if (BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(INGOT)) {
                ResourceLocation of = saved(stack, MATERIAL) instanceof CompoundTag t ? ResourceLocation.tryParse(t.getString("material")) : null;
                if (of != null) Milestones.award(player, of.withPrefix("forged/"));
            } else if (refined(saved(stack, REFINEMENT)) || refined(saved(stack, PARTS)) || refined(saved(stack, MODULES))) {
                Milestones.award(player, "forge/refined");
            }
        }
    }

    /** A component as it would be saved, null if the stack hasn't got it. */
    @Nullable
    private static Tag saved(ItemStack stack, ResourceLocation component) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(component);
        return type == null ? null : saved(stack, type);
    }

    @Nullable
    private static <T> Tag saved(ItemStack stack, DataComponentType<T> type) {
        T value = stack.get(type);
        return value == null || type.codec() == null ? null : type.codec().encodeStart(NbtOps.INSTANCE, value).result().orElse(null);
    }

    /**
     * Whether anything in it has been refined, some way down: Toolforge before 1.0 lists what was {@code taken} for
     * each part, since then what was {@code honed} into each module.
     */
    static boolean refined(@Nullable Tag tag) {
        if (tag instanceof ListTag list) return list.stream().anyMatch(Forged::refined);
        if (!(tag instanceof CompoundTag t)) return false;
        return !t.getList("taken", Tag.TAG_STRING).isEmpty() || !t.getList("honed", Tag.TAG_STRING).isEmpty()
                || t.getAllKeys().stream().anyMatch(k -> refined(t.get(k)));
    }

    private static ResourceLocation toolforge(String path) {
        return ResourceLocation.fromNamespaceAndPath("toolforge", path);
    }
}
