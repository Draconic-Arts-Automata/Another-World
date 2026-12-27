package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where a called player came from. Saved with the player for as long as they serve, so they always get back.
 *  @param spiritual whether they had no body of flesh there */
public record Home(ResourceKey<Level> dimension, Vec3 pos, boolean spiritual, boolean demon) {
    public static final Codec<Home> CODEC = RecordCodecBuilder.create(i -> i.group(
        ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Home::dimension),
        Vec3.CODEC.fieldOf("pos").forGetter(Home::pos),
        Codec.BOOL.fieldOf("spiritual").forGetter(Home::spiritual),
        Codec.BOOL.fieldOf("demon").forGetter(Home::demon)
    ).apply(i, Home::new));
}
