package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import io.github.manasmods.tensura.config.race.RaceConfig;

/**
 * A race's numbers, in the shape Tensura's own race configs have (so its race template applies them): the aura and
 * magicule a new member starts with, and what the race adds to size, health, spiritual health, attack and movement.
 */
public final class Stats extends RaceConfig.Default {
    private final double minAura, maxAura, minMagicule, maxMagicule;
    private double size, maxHealth, maxSpiritualHealth, attack, attackSpeed, knockbackResistance, movementSpeed, swimSpeed;

    private Stats(double minAura, double maxAura, double minMagicule, double maxMagicule) {
        this.minAura = minAura;
        this.maxAura = maxAura;
        this.minMagicule = minMagicule;
        this.maxMagicule = maxMagicule;
    }

    /** Aura and magicule ranges. */
    public static Stats of(double minAura, double maxAura, double minMagicule, double maxMagicule) {
        return new Stats(minAura, maxAura, minMagicule, maxMagicule);
    }

    /** Health, spiritual health and attack added. */
    public Stats body(double maxHealth, double maxSpiritualHealth, double attack) {
        this.maxHealth = maxHealth;
        this.maxSpiritualHealth = maxSpiritualHealth;
        this.attack = attack;
        return this;
    }

    public Stats size(double size) {
        this.size = size;
        return this;
    }

    public Stats speed(double movementSpeed) {
        this.movementSpeed = movementSpeed;
        return this;
    }

    public Stats attackSpeed(double attackSpeed) {
        this.attackSpeed = attackSpeed;
        return this;
    }

    public Stats knockback(double knockbackResistance) {
        this.knockbackResistance = knockbackResistance;
        return this;
    }

    public Stats swim(double swimSpeed) {
        this.swimSpeed = swimSpeed;
        return this;
    }

    @Override public double getMinAura() { return minAura; }
    @Override public double getMaxAura() { return maxAura; }
    @Override public double getMinMagicule() { return minMagicule; }
    @Override public double getMaxMagicule() { return maxMagicule; }
    @Override public double getSize() { return size; }
    @Override public double getMaxHealth() { return maxHealth; }
    @Override public double getMaxSpiritualHealth() { return maxSpiritualHealth; }
    @Override public double getAttack() { return attack; }
    @Override public double getAttackSpeed() { return attackSpeed; }
    @Override public double getKnockbackResistance() { return knockbackResistance; }
    @Override public double getMovementSpeed() { return movementSpeed; }
    @Override public double getSwimSpeed() { return swimSpeed; }
}
