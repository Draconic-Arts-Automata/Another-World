package nz.co.draconicartsautomata.tensura_anotherworld.magicules.network;

import nz.co.draconicartsautomata.tensura_anotherworld.magicules.MagiculesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.core.Absorption;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.world.MonsterBirths;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Comparator;
import java.util.List;

/**
 * What the Magicules tab shows for where the player stands: the density machines and conversions use, the
 * chunk's Tensura numbers, how much of it is creatures' saturation, and what turns into what here.
 *
 * @param forBirths  how much of the density counts for monsters forming here (players' own doesn't)
 * @param birthsFrom from how much on they do; 0: they never do in this world
 */
public record MagiculeView(double density, double current, double max, double base, double saturation,
                           int chunkX, int chunkZ, List<Conversion> conversions, double forBirths, double birthsFrom) {

    /** A conversion rule, what a block absorbs for it and how much of that it takes in a minute here (0 = too thin). */
    public record Conversion(String from, String to, double minDensity, double absorbs, double perMinute) {
        static final Codec<Conversion> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("from").forGetter(Conversion::from),
                Codec.STRING.fieldOf("to").forGetter(Conversion::to),
                Codec.DOUBLE.fieldOf("min_density").forGetter(Conversion::minDensity),
                Codec.DOUBLE.fieldOf("absorbs").forGetter(Conversion::absorbs),
                Codec.DOUBLE.fieldOf("per_minute").forGetter(Conversion::perMinute)).apply(i, Conversion::new));
    }

    public static final Codec<MagiculeView> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("density").forGetter(MagiculeView::density),
            Codec.DOUBLE.fieldOf("current").forGetter(MagiculeView::current),
            Codec.DOUBLE.fieldOf("max").forGetter(MagiculeView::max),
            Codec.DOUBLE.fieldOf("base").forGetter(MagiculeView::base),
            Codec.DOUBLE.fieldOf("saturation").forGetter(MagiculeView::saturation),
            Codec.INT.fieldOf("chunk_x").forGetter(MagiculeView::chunkX),
            Codec.INT.fieldOf("chunk_z").forGetter(MagiculeView::chunkZ),
            Conversion.CODEC.listOf().fieldOf("conversions").forGetter(MagiculeView::conversions),
            Codec.DOUBLE.fieldOf("for_births").forGetter(MagiculeView::forBirths),
            Codec.DOUBLE.fieldOf("births_from").forGetter(MagiculeView::birthsFrom)).apply(i, MagiculeView::new));

    public static MagiculeView of(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        double density = TensuraBridge.density(level, pos), max = TensuraBridge.effectiveMax(chunk);
        List<Conversion> conversions = Magicules.CONVERSIONS.all().values().stream()
                .sorted(Comparator.comparingDouble(r -> r.minDensity()))
                .map(r -> new Conversion(r.from().toString(), r.to().toString(), r.minDensity(), r.absorbs(),
                        r.absorbsAt(max) ? Absorption.drawn(max, 1, 60, MagiculesConfig.BLOCK_SHARE.get(), MagiculesConfig.CHUNK_SHARE.get()) : 0)).toList();
        return new MagiculeView(density, TensuraBridge.current(chunk), TensuraBridge.effectiveMax(chunk), TensuraBridge.baseMax(chunk),
                chunk.getData(ModRegistries.SATURATION).offset(), chunk.getPos().x, chunk.getPos().z, conversions,
                MonsterBirths.density(level, chunk.getPos().x, chunk.getPos().z), MonsterBirths.from(level));
    }
}
