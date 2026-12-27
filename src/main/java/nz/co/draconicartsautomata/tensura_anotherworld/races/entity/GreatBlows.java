package nz.co.draconicartsautomata.tensura_anotherworld.races.entity;

import io.github.manasmods.tensura.damage.TensuraDamageSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;

/**
 * What a True Dragon or an elemental lord does goes through resistances: Tensura lets one with a resistance ignore whatever takes less than
 * half of the health they have left, which is nearly every blow of a long fight. A nullification still stops it.
 */
public final class GreatBlows {
    private static final float THROUGH_RESISTANCE = 1;

    private GreatBlows() {
    }

    /** Asked before anything else looks at a blow. */
    public static void pierce(EntityInvulnerabilityCheckEvent event) {
        Entity by = event.getSource().getEntity();
        if (event.getEntity().level().isClientSide() || !(by instanceof TrueDragon || by instanceof ElementalLord || by instanceof Avarel)) return;
        TensuraDamageSource t = (TensuraDamageSource) (Object) event.getSource();
        if (t.tensura$getResistanceBypassLevel() < THROUGH_RESISTANCE) t.tensura$setResistanceBypassLevel(THROUGH_RESISTANCE);
    }
}
