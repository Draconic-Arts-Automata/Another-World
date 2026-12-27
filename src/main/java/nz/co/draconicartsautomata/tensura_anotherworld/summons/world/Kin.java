package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What can be called: a demon (no element), or a spirit of an element Tensura has creatures for. */
public record Kin(@Nullable Affinity element) {
    public static final Kin DEMON = new Kin(null);
    /** The elements people call spirits of: Tensura has no spirit creatures of light or darkness. */
    public static final List<Affinity> SPIRITS =
        List.of(Affinity.FLAME, Affinity.WATER, Affinity.WIND, Affinity.EARTH, Affinity.SPACE);

    public boolean demon() {
        return element == null;
    }

    /** @param rank 0 is a medium spirit or lesser daemon, 1 a greater one, 2 an arch daemon */
    public EntityType<? extends Mob> creature(int rank) {
        if (demon()) {
            return switch (rank) {
                case 0 -> MonsterEntityTypes.LESSER_DAEMON.get();
                case 1 -> MonsterEntityTypes.GREATER_DAEMON.get();
                default -> MonsterEntityTypes.ARCH_DAEMON.get();
            };
        }
        boolean greater = rank > 0;
        return switch (element) {
            case WATER -> greater ? MonsterEntityTypes.UNDINE.get() : MonsterEntityTypes.AQUA_FROG.get();
            case WIND -> greater ? MonsterEntityTypes.SYLPHIDE.get() : MonsterEntityTypes.FEATHERED_SERPENT.get();
            case EARTH -> greater ? MonsterEntityTypes.WAR_GNOME.get() : MonsterEntityTypes.BEAST_GNOME.get();
            case SPACE -> greater ? MonsterEntityTypes.AKASH.get() : MonsterEntityTypes.WINGED_CAT.get();
            default -> greater ? MonsterEntityTypes.IFRIT.get() : MonsterEntityTypes.SALAMANDER.get();
        };
    }

    public MagicCircleVariant circle() {
        if (demon()) {
            return MagicCircleVariant.DEMON;
        }
        return switch (element) {
            case FLAME -> MagicCircleVariant.FLAME;
            case WATER -> MagicCircleVariant.WATER;
            case WIND -> MagicCircleVariant.WIND;
            case EARTH -> MagicCircleVariant.EARTH;
            case SPACE -> MagicCircleVariant.SPACE;
            case LIGHT -> MagicCircleVariant.LIGHT;
            case DARKNESS -> MagicCircleVariant.DARK;
        };
    }

    public ParticleOptions particle() {
        if (demon()) {
            return ParticleTypes.SOUL_FIRE_FLAME;
        }
        int c = element.color();
        return new DustParticleOptions(new Vector3f((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F), 1.5F);
    }

    /** "a demon", or "a spirit of fire". */
    public Component name() {
        return demon() ? Component.translatable("summons.tensura_anotherworld.demon")
            : Component.translatable("summons.tensura_anotherworld.spirit",
                Component.translatable("element.tensura_anotherworld." + element.getSerializedName()));
    }

    public String id() {
        return demon() ? "demon" : element.getSerializedName();
    }

    public static Kin byId(String id) {
        return Affinity.byName(id).map(Kin::new).orElse(DEMON);
    }
}
