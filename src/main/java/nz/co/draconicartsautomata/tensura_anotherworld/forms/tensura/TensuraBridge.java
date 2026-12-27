package nz.co.draconicartsautomata.tensura_anotherworld.forms.tensura;

import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.tensura.effect.template.ITransformation;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Every call into Tensura / ManasCore goes through here, so an API change touches one file. */
public final class TensuraBridge {
    private TensuraBridge() {
    }

    /** The creature's Tensura race id, if it has a race. */
    public static Optional<String> race(LivingEntity entity) {
        return RaceAPI.getRaceFrom(entity).getRace().map(r -> r.getRaceId().toString());
    }

    /** The race's display name, if it has a race. */
    public static Optional<Component> raceName(LivingEntity entity) {
        return RaceAPI.getRaceFrom(entity).getRace().<Component>map(r -> r.getDisplayName());
    }

    /** Ids of the active effects that are Tensura transformations (Beast Transformation, Dragon Mode...). */
    public static List<String> transformations(LivingEntity entity) {
        List<String> out = new ArrayList<>();
        for (MobEffectInstance e : entity.getActiveEffects()) {
            if (e.getEffect().value() instanceof ITransformation) {
                e.getEffect().unwrapKey().ifPresent(k -> out.add(k.location().toString()));
            }
        }
        return out;
    }

    /** A True Demon Lord (Tensura's awakening). */
    public static boolean trueDemonLord(LivingEntity entity) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        return existence != null && existence.isTrueDemonLord();
    }

    /** A True Hero (Tensura's awakening). */
    public static boolean trueHero(LivingEntity entity) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        return existence != null && existence.isTrueHero();
    }

    /** The magicules the creature holds now. */
    public static double magicules(LivingEntity entity) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        return existence == null ? 0 : existence.getMagicule();
    }

    /** Spends {@code amount} magicules; false (and nothing spent) if the creature doesn't have them. */
    public static boolean spend(LivingEntity entity, double amount) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence == null || existence.getMagicule() < amount) return false;
        existence.setMagicule(existence.getMagicule() - amount);
        existence.markDirty();
        return true;
    }
}
