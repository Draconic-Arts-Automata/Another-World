package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

/**
 * One active power of an ultimate - a mode of the skill, used with Tensura's ability keys. Tensura charges
 * {@link #magicules()} before {@link #use} runs; a use that returns true starts the {@link #cooldown()}.
 */
public interface Ability {
    /** Mode id: named by {@code skills.skill.mode.<id>} in the lang file. */
    String id();

    /** Magicules a use costs. */
    double magicules();

    /** Ticks before it can be used again (rounded up to whole seconds: ManasCore counts cooldowns in seconds). */
    int cooldown();

    /** Does it; false if it found nothing to do (no cooldown then - the magicules are refunded by the caller). */
    boolean use(Use use);
}
