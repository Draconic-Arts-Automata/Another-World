package nz.co.draconicartsautomata.tensura_anotherworld.races.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * How strong one race ability is, from {@code data/<ns>/races/ability/<ability>.json}: seconds of rest between uses,
 * seconds its effects last, its reach in blocks, its power (blows: times the user's attack damage; leaps: blocks up;
 * otherwise the effect's level) and what each later stage of a race adds to duration and reach (0.5: half again).
 */
public record KeyPower(double cooldown, double duration, double range, double power, double perStage) {
    public static final Codec<KeyPower> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.doubleRange(0, 3600).fieldOf("cooldown").forGetter(KeyPower::cooldown),
            Codec.doubleRange(0, 600).optionalFieldOf("duration", 0.0).forGetter(KeyPower::duration),
            Codec.doubleRange(0, 64).optionalFieldOf("range", 0.0).forGetter(KeyPower::range),
            Codec.doubleRange(0, 100).optionalFieldOf("power", 1.0).forGetter(KeyPower::power),
            Codec.doubleRange(0, 10).optionalFieldOf("per_stage", 0.5).forGetter(KeyPower::perStage)
    ).apply(i, KeyPower::new));

    /** At a race's stage (1: the first with this ability). */
    public KeyPower at(int stage) {
        double f = 1 + perStage * Math.max(0, stage - 1);
        return new KeyPower(cooldown, duration * f, range * f, power, perStage);
    }

    /** Seconds still to rest at {@code now} (game ticks) after a use at {@code last} (0: never used). */
    public int resting(long last, long now) {
        double left = cooldown - (now - last) / 20.0;
        return last <= 0 || now < last || left <= 0 ? 0 : (int) Math.ceil(left);
    }
}
