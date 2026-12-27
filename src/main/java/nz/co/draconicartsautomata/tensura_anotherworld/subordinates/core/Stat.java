package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core;

import java.util.Locale;
import java.util.Optional;

/**
 * What a subordinate's growth is measured by. EP is read live from Tensura; every other stat is tallied on the
 * subordinate as it happens ({@code world/Tracking}) and kept on it.
 */
public enum Stat {
    EP(false),
    KILLS,
    /** Kills while it is night. */
    NIGHT_KILLS,
    /** Kills standing where the light is 7 or less. */
    DARK_KILLS,
    /** Kills while it (or its prey) is in water. */
    WATER_KILLS,
    /** Kills while off the ground and out of water. */
    AIRBORNE_KILLS,
    /** Kills by a fire blow, or of prey on fire. */
    FIRE_KILLS,
    /** Melee kills with a sword in hand. */
    SWORD_KILLS,
    /** Kills by an arrow it shot. */
    BOW_KILLS,
    /** Kills of creatures with less than half its EP. */
    WEAKER_KILLS,
    MAGIC_USERS_KILLED,
    SLIMES_KILLED,
    SPIDERS_KILLED,
    /** Spiders and insects. */
    INSECTS_KILLED,
    CENTIPEDES_KILLED,
    /** Orc Lords and Orc Disasters. */
    ORC_LORDS_KILLED,
    /** Charybdis killed, or its meat eaten. */
    CHARYBDIS,
    /** Undead slain near it by its master or the master's other subordinates. */
    UNDEAD_SLAIN_NEARBY,
    /** Kills by predation or absorption. */
    MOBS_EATEN,
    DAMAGE_TAKEN,
    PROJECTILE_DAMAGE_TAKEN,
    /** Hits it lived through that left it under a quarter of its health. */
    NEAR_DEATH,
    BLOCKS_SWUM,
    BLOCKS_FLOWN,
    /** Blocks dug out as a miner or quarrier. */
    BLOCKS_MINED,
    /** Blocks broken of any kind (mined, felled). */
    BLOCKS_BROKEN,
    /** Items it crafted, or its master crafted near it. */
    ITEMS_CRAFTED,
    /** Items it smelted or cooked, or its master took from a furnace near it. */
    ITEMS_SMELTED,
    /** Items crafted or smelted with it and its master near each other. */
    CRAFTED_NEAR_MASTER,
    MEAT_EATEN,
    SPIDER_EYES_EATEN,
    /** Tensura magic it cast. */
    SPELLS_CAST,
    /** Health taken from others by draining blows. */
    HEALTH_DRAINED;

    private final boolean tallied;

    Stat() {
        this(true);
    }

    Stat(boolean tallied) {
        this.tallied = tallied;
    }

    /** False for EP (read from Tensura, not counted). */
    public boolean tallied() {
        return tallied;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Stat> byId(String id) {
        for (Stat s : values()) if (s.id().equals(id)) return Optional.of(s);
        return Optional.empty();
    }
}
