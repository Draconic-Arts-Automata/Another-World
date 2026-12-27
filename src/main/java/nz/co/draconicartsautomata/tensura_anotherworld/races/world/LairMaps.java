package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

/** A master cartographer may know where the storm never ends, or the snow: their map leads to the dragon's lair. */
public final class LairMaps {
    private static final int MASTER = 5, EMERALDS = 32;

    private LairMaps() {
    }

    public static void register(IEventBus bus) {
        bus.addListener((VillagerTradesEvent event) -> {
            if (event.getType() != VillagerProfession.CARTOGRAPHER) return;
            for (DragonKind kind : DragonKind.values()) if (kind.home() == Level.OVERWORLD) event.getTrades().get(MASTER).add((trader, random) -> offer(trader, kind));
        });
    }

    private static MerchantOffer offer(Entity trader, DragonKind kind) {
        if (!(trader.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return null;
        BlockPos lair = DragonLairs.find(level, kind, true);
        if (lair == null) return null;
        ItemStack map = MapItem.create(level, lair.getX(), lair.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, lair, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, Component.translatable("filled_map.tensura_anotherworld." + kind.getSerializedName() + "_lair"));
        return new MerchantOffer(new ItemCost(Items.EMERALD, EMERALDS), Optional.of(new ItemCost(Items.COMPASS)), map, 1, 30, 0.2F);
    }
}
