package nz.co.draconicartsautomata.tensura_anotherworld.people.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A building drawn in text, as the nation draws its buildings: {@code layers} from the floor up, each a list of rows
 * north to south, each row's characters west to east, every character a block from {@code key} ("minecraft:oak_door[
 * half=lower,facing=south]"). A space leaves the ground as it is; {@code S} is air where someone of the household
 * stands (a child, {@code s}). The door is on the south side (the last row): houses are turned to face the hamlet's
 * middle.
 */
public record HouseLayout(Map<String, String> key, List<List<String>> layers) {
    public static final Codec<HouseLayout> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("key").forGetter(HouseLayout::key),
            Codec.STRING.listOf().listOf().fieldOf("layers").forGetter(HouseLayout::layers)
    ).apply(i, HouseLayout::new));
    private static final Map<String, BlockState> STATES = new HashMap<>();

    public int width() {
        return layers.get(0).get(0).length();
    }

    public int depth() {
        return layers.get(0).size();
    }

    public int height() {
        return layers.size();
    }

    /** The character at x (west to east), y (up from the floor), z (north to south); ' ' past the edges. */
    public char at(int x, int y, int z) {
        String row = layers.get(y).get(z);
        return x < row.length() ? row.charAt(x) : ' ';
    }

    /** The block for a character: null to leave the ground; air for a person's place. */
    public @Nullable BlockState block(char c) {
        if (c == ' ') return null;
        if (c == 'S' || c == 's') return Blocks.AIR.defaultBlockState();
        String id = key.get(String.valueOf(c));
        if (id == null) throw new IllegalStateException("house layout: no block for '" + c + "'");
        synchronized (STATES) {                       // worldgen runs on several threads
            return STATES.computeIfAbsent(id, HouseLayout::parse);
        }
    }

    private static BlockState parse(String id) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), id, false).blockState();
        } catch (Exception e) {
            throw new IllegalStateException("house layout: bad block '" + id + "'", e);
        }
    }
}
