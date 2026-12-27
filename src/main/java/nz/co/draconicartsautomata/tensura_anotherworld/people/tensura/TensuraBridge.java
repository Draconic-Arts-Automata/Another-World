package nz.co.draconicartsautomata.tensura_anotherworld.people.tensura;

import io.github.manasmods.manascore.race.api.RaceAPI;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Every call into Tensura / ManasCore (and Forms) goes through here. */
public final class TensuraBridge {
    private static final ResourceLocation FORM_STATE = ResourceLocation.fromNamespaceAndPath("tensura_anotherworld", "state");

    private TensuraBridge() {
    }

    /** Gives the creature a Tensura race (its EP, skills and race abilities follow, as for anyone). */
    public static void setRace(LivingEntity e, String race) {
        ResourceLocation id = ResourceLocation.tryParse(race);
        if (id != null) RaceAPI.getRaceFrom(e).setRace(id, false);
    }

    /**
     * Lets Forms draw the person as their race's body (a goblin person as a goblin): Forms follows any creature that
     * carries its state. Found by id - People doesn't need Forms to run.
     */
    public static void showBody(LivingEntity e) {
        AttachmentType<?> type = NeoForgeRegistries.ATTACHMENT_TYPES.get(FORM_STATE);
        if (type != null) e.getData(type);
    }
}
