package nz.co.draconicartsautomata.tensura_anotherworld.magicules.compat.jade;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.SaturationTicker;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

/** Jade (optional): what a metal has absorbed, what it needs and what it becomes, when looked at. */
@WailaPlugin
public final class MagiculesJade implements IWailaPlugin {
    private static final ResourceLocation ID = Magicules.id("absorption");
    private static final String K = "tensura_anotherworld.jade.";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Data.INSTANCE, Block.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Lines.INSTANCE, Block.class);
    }

    private enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof ServerLevel level)) return;
            SaturationTicker.progress(level, accessor.getPosition()).ifPresent(p -> {
                CompoundTag out = new CompoundTag();
                out.putDouble("held", p.held());
                out.putDouble("needed", p.needed());
                out.putDouble("density", p.minDensity());
                out.putBoolean("active", p.active());
                out.putString("target", BuiltInRegistries.BLOCK.getKey(p.target()).toString());
                tag.put(ID.toString(), out);
            });
        }

        @Override
        public ResourceLocation getUid() {
            return ID;
        }
    }

    private enum Lines implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!accessor.getServerData().contains(ID.toString())) return;
            CompoundTag data = accessor.getServerData().getCompound(ID.toString());
            if (data.getBoolean("active") || data.getDouble("held") > 0) {
                tooltip.add(Component.translatable(K + "absorbed", fmt(data.getDouble("held")), fmt(data.getDouble("needed"))));
            }
            if (data.getBoolean("active")) {
                ResourceLocation target = ResourceLocation.tryParse(data.getString("target"));
                if (target != null) tooltip.add(Component.translatable(K + "becomes", BuiltInRegistries.BLOCK.get(target).getName()));
            } else {
                tooltip.add(Component.translatable(K + "needs", fmt(data.getDouble("density"))));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return ID;
        }
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%,.0f", v);
    }
}
