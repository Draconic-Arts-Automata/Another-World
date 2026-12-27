package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.Mineral;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** The minerals Deus Ex Machina can make in this pack ({@link Mineral} data whose blocks exist), in order. */
public final class Minerals {
    private static final DataRegistry<Mineral> DATA = new DataRegistry<>(Skills.MOD_ID, "skills/mineral", "mineral", Mineral.CODEC);

    /** A mineral that can be made here. */
    record Makes(ResourceLocation id, Mineral mineral, Block stone, Block deepslate) {
    }

    private Minerals() {
    }

    public static void register() {
        DATA.listen();
    }

    static List<Makes> all() {
        List<Makes> out = new ArrayList<>();
        DATA.all().forEach((id, m) -> m.made(BuiltInRegistries.BLOCK::containsKey).ifPresent(o ->
                out.add(new Makes(id, m, BuiltInRegistries.BLOCK.get(o.in(false)), BuiltInRegistries.BLOCK.get(o.in(true))))));
        out.sort(Comparator.comparingInt(m -> m.mineral().order()));          // equal orders stay sorted by id
        return out;
    }

    /** The one chosen by id; the first if it isn't (or no longer) one of them. */
    static Makes chosen(List<Makes> all, String id) {
        return all.stream().filter(m -> m.id().toString().equals(id)).findFirst().orElse(all.getFirst());
    }

    static Makes after(List<Makes> all, String id) {
        return all.get((all.indexOf(chosen(all, id)) + 1) % all.size());
    }

    /** The mineral a block is an ore of. */
    static Optional<Makes> of(List<Makes> all, BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return all.stream().filter(m -> m.mineral().is(id)).findFirst();
    }
}
