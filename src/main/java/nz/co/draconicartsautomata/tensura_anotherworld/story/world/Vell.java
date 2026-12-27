package nz.co.draconicartsautomata.tensura_anotherworld.story.world;

import com.mojang.datafixers.util.Pair;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.Hollow;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import nz.co.draconicartsautomata.tensura_anotherworld.story.core.Script;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;

/** The silent town: where it is, the map that leads there, and the Hollow in its streets. */
final class Vell {
    static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, Races.id("vell"));
    private static final String AT = "vell ";
    private static final String MARK = "tensura_anotherworld_vell";
    private static final int MOST = 9;
    private static final int RINGS = 10;

    private Vell() {
    }

    static boolean inside(ServerLevel level, BlockPos pos) {
        Structure vell = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(KEY);
        return vell != null && level.structureManager().getStructureAt(pos, vell).isValid();
    }

    /** Whoever sets foot in the town has found it. The Hollow stand in its streets until the names go home. */
    static void second(ServerPlayer p, @Nullable Script.Beat beat) {
        if (p.tickCount % 40 == 0 && !Milestones.has(p, "story/found_vell") && inside(p.serverLevel(), p.blockPosition())) {
            Milestones.award(p, "story/found_vell");
        }
        if (beat == null || p.tickCount % 60 != 0 || p.level().dimension() != Level.OVERWORLD || p.isCreative()
                || Story.script().index(beat.id()) >= Story.script().index("ending") || !inside(p.serverLevel(), p.blockPosition())
                || Teller.hollows(p, 40.0).size() >= MOST) {
            return;
        }
        BlockPos at = Teller.stand(p.serverLevel(), p.blockPosition(), 11, 26, p.getRandom());
        if (at != null && inside(p.serverLevel(), at)) {
            Hollow.rise(p.serverLevel(), at, null);
        }
    }

    @Nullable
    static BlockPos find(ServerPlayer p) {
        StoryState s = Teller.state(p);
        for (String f : s.flags) {
            if (f.startsWith(AT)) {
                String[] xz = f.substring(AT.length()).split(" ");
                return new BlockPos(Integer.parseInt(xz[0]), 64, Integer.parseInt(xz[1]));
            }
        }
        ServerLevel level = p.server.overworld();
        Holder<Structure> vell = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(KEY).orElse(null);
        if (vell == null || !level.getServer().getWorldData().worldGenOptions().generateStructures()) {
            return null;
        }
        BlockPos from = p.level() == level ? p.blockPosition() : level.getSharedSpawnPos();
        for (BlockPos about : new BlockPos[]{from, from.offset(9000, 0, 0), from.offset(-9000, 0, 0)}) {
            Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(vell), about, RINGS, false);
            if (found != null) {
                s.flags.add(AT + found.getFirst().getX() + " " + found.getFirst().getZ());
                return found.getFirst();
            }
        }
        return null;
    }

    static boolean needsMap(ServerPlayer p) {
        return !p.getInventory().contains(stack -> stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(MARK));
    }

    /** Oszra's map. In a world without Vell, she has brought the register herself: the story never stops for want of a town. */
    static void giveMap(ServerPlayer p) {
        BlockPos at = find(p);
        if (at == null) {
            Teller.state(p).held.add("advancement tensura_anotherworld:story/found_vell");
            Teller.give(p, new ItemStack(Story.REGISTER.get()));
            return;
        }
        ServerLevel level = p.server.overworld();
        ItemStack map = MapItem.create(level, at.getX(), at.getZ(), (byte) 3, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, at, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, Component.translatable("filled_map.tensura_anotherworld.vell"));
        CompoundTag mark = new CompoundTag();
        mark.putBoolean(MARK, true);
        map.set(DataComponents.CUSTOM_DATA, CustomData.of(mark));
        Teller.give(p, map);
        p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.story.vell_at", at.getX(), at.getZ()).withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
