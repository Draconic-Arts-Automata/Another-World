package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.util.StringRepresentable;

/**
 * The element an elemental embodies - Tensura's seven ({@code tensura:darkness}... minus holy) - and the Tensura skills
 * it grows into: the body (transform and resistance), then manipulation, then nullification and magic, then dominion.
 * Light and darkness have no manipulation skill in Tensura; their magic transform comes a stage earlier instead.
 */
public enum Affinity implements StringRepresentable {
    FLAME(0xFF6A2A, "flame_transform", "flame_attack_resistance", "flame_manipulation", "flame_attack_nullification",
            "magic_flame_transform", "flame_domination"),
    WATER(0x3D8BFF, "water_transform", "water_attack_resistance", "water_manipulation", "water_attack_nullification",
            "magic_water_transform", "water_domination"),
    WIND(0x7DE8A0, "wind_transform", "wind_attack_resistance", "wind_manipulation", "wind_attack_nullification",
            "magic_wind_transform", "wind_domination"),
    EARTH(0xB38A4E, "earth_transform", "earth_attack_resistance", "earth_manipulation", "earth_attack_nullification",
            "magic_earth_transform", "earth_domination"),
    SPACE(0xD36BFF, "space_transform", "spatial_attack_resistance", "spatial_manipulation", "spatial_attack_nullification",
            "magic_space_transform", "spatial_domination"),
    LIGHT(0xFFF3A8, "light_transform", "light_attack_resistance", "magic_light_transform", "light_attack_nullification",
            "heavenly_eye", "sacred_haki"),
    DARKNESS(0x5B2C8F, "darkness_transform", "darkness_attack_resistance", "magic_darkness_transform", "darkness_attack_nullification",
            "shadow_motion", "demon_lord_haki");

    public static final com.mojang.serialization.Codec<Affinity> CODEC = StringRepresentable.fromEnum(Affinity::values);

    private final int color;
    /** Tensura skill paths, one tier each after the first two: body, body, second, third, third, fourth. */
    private final String transform, resistance, second, nullification, third, fourth;

    Affinity(int color, String transform, String resistance, String second, String nullification, String third, String fourth) {
        this.color = color;
        this.transform = transform;
        this.resistance = resistance;
        this.second = second;
        this.nullification = nullification;
        this.third = third;
        this.fourth = fourth;
    }

    public int color() {
        return color;
    }

    /** The Tensura skills (paths in {@code tensura:}) an elemental of this element has at a stage (1 lesser - 4 lord). */
    public List<String> skills(int stage) {
        return switch (stage) {
            case 1 -> List.of(transform, resistance);
            case 2 -> List.of(transform, resistance, second);
            case 3 -> List.of(transform, nullification, second, third);
            default -> List.of(transform, nullification, second, third, fourth);
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Affinity> byName(String name) {
        for (Affinity a : values()) if (a.getSerializedName().equals(name)) return Optional.of(a);
        return Optional.empty();
    }
}
