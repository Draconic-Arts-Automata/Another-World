package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * A race's body - a kobold, a pixie, an insectar - as Forms draws a player or a person of that race (forms data maps
 * the race to it). It is only ever a stand-in: it has no goals and doesn't spawn on its own.
 */
public class BodyEntity extends PathfinderMob {
    public BodyEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.25);
    }
}
