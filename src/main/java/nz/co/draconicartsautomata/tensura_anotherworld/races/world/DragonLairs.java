package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import com.mojang.datafixers.util.Pair;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jetbrains.annotations.Nullable;

/** Where the True Dragons sleep: one lair each ({@code <kind>_lair}), told by maps and by the dragons themselves. */
public final class DragonLairs {
    private DragonLairs() {
    }

    /** That dragon's lair, or null if this world has none (or {@code unseen} and it was mapped before). */
    @Nullable
    static BlockPos find(ServerLevel level, DragonKind kind, boolean unseen) {
        if (!level.getServer().getWorldData().worldGenOptions().generateStructures()) return null;
        Holder<Structure> lair = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getHolder(ResourceKey.create(Registries.STRUCTURE, Races.id(kind.getSerializedName() + "_lair"))).orElse(null);
        if (lair == null) return null;
        Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(lair), BlockPos.ZERO, 100, unseen);
        return found == null ? null : found.getFirst();
    }

    /** A dragon tells of the first of the others whose lair they have not found yet. */
    public static void tell(ServerPlayer player) {
        for (DragonKind kind : DragonKind.values()) {
            ServerLevel there = player.server.getLevel(kind.home());
            if (there == null || Milestones.has(player, "found/" + kind.getSerializedName() + "_lair")) continue;
            BlockPos lair = find(there, kind, false);
            if (lair == null) continue;
            player.sendSystemMessage(Component.translatable("message.tensura_anotherworld.dragon.where." + kind.getSerializedName(), kind.title(), about(lair.getX()), about(lair.getZ()))
                    .withStyle(ChatFormatting.AQUA));
            return;
        }
    }

    private static int about(int block) {
        return Math.round(block / 50F) * 50;
    }
}
