package nz.co.draconicartsautomata.tensura_anotherworld.nation.arena.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * How strong somebody who comes for one match is, against whoever they are measured by ({@code data/<ns>/nation/stand_in/<id>.json}):
 * the game's own numbers say nothing of EP, skills, enchantments or what armour keeps off.
 *
 * @param seconds how long one just as strong lasts under the other's blows, if every one of them lands
 * @param strike  what one of their blows takes of the other's full health, after armour
 * @param pierce  how far their blows go through resistances, on Tensura's scale: 0 not, 1 through resistances, 2 through nullifications too
 * @param steady  how much of a blow's push they stand against, 0 to 1: whoever strikes and steps back would else never be reached
 * @param skills  how much harder one of this EP fights than with the weapon alone, for the skills they have; between two entries by degrees
 * @param weapons what they hold from which EP on
 */
public record StandInRule(double seconds, double strike, double pierce, double steady, List<Skill> skills, List<Weapon> weapons) {
    public record Skill(double ep, double times) {
        static final Codec<Skill> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(1, 1e12).fieldOf("ep").forGetter(Skill::ep),
                Codec.doubleRange(0.1, 100).fieldOf("times").forGetter(Skill::times)).apply(i, Skill::new));
    }

    public record Weapon(double ep, String item) {
        static final Codec<Weapon> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0, 1e12).fieldOf("ep").forGetter(Weapon::ep),
                Codec.STRING.fieldOf("item").forGetter(Weapon::item)).apply(i, Weapon::new));
    }

    /** Blows a second that can hurt at most: the game lets nobody be hurt more often. */
    private static final double FASTEST = 2;
    /** A blow before armour, against what is left of it: at most. */
    private static final double HARDEST = 25;

    public static final Codec<StandInRule> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.doubleRange(0.5, 600).fieldOf("seconds").forGetter(StandInRule::seconds),
            Codec.doubleRange(0, 1).fieldOf("strike").forGetter(StandInRule::strike),
            Codec.doubleRange(0, 2).optionalFieldOf("pierce", 0.0).forGetter(StandInRule::pierce),
            Codec.doubleRange(0, 1).optionalFieldOf("steady", 0.0).forGetter(StandInRule::steady),
            Skill.CODEC.listOf().optionalFieldOf("skills", List.of()).forGetter(StandInRule::skills),
            Weapon.CODEC.listOf().optionalFieldOf("weapons", List.of()).forGetter(StandInRule::weapons)).apply(i, StandInRule::new));

    /** How much harder somebody of this EP fights than with the weapon alone. */
    public double times(double ep) {
        Skill below = null;
        for (Skill s : skills) {
            if (s.ep > ep) {
                if (below == null) return s.times;
                double way = Math.log(ep / below.ep) / Math.log(s.ep / below.ep);
                return below.times + (s.times - below.times) * way;
            }
            below = s;
        }
        return below == null ? 1 : below.times;
    }

    /** What they hold; empty: nothing. */
    public String weapon(double ep) {
        String out = "";
        for (Weapon w : weapons) if (ep >= w.ep) out = w.item;
        return out;
    }

    /** Their health, against one whose blow does {@code blow} to them, {@code speed} times a second. */
    public double health(double blow, double speed, double ep, double near) {
        return Math.max(10, blow * Math.min(FASTEST, speed) * seconds * times(ep) * near);
    }

    /** Their blow, against one of this full health whose armour leaves {@code taken} of a blow. */
    public double blow(double health, DoubleUnaryOperator taken, double near) {
        double wanted = health * strike * near;
        return before(taken, wanted, wanted * HARDEST);
    }

    /** The blow of which {@code wanted} is left, at most {@code most}; less armour for a harder blow is no matter, as long as more is left of more. */
    static double before(DoubleUnaryOperator taken, double wanted, double most) {
        double low = 0, high = most;
        if (taken.applyAsDouble(high) <= wanted) return high;
        for (int i = 0; i < 40; i++) {
            double mid = (low + high) / 2;
            if (taken.applyAsDouble(mid) < wanted) low = mid;
            else high = mid;
        }
        return high;
    }
}
