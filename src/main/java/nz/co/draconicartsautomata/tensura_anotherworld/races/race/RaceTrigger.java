package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Advancement criterion {@code tensura_anotherworld:race}: the player became one of the listed races (set or evolved into it) - what
 * the quests' race milestones wait on. <pre>{@code { "trigger": "tensura_anotherworld:race", "conditions": { "races": ["tensura_anotherworld:pixie"] } }}</pre>
 */
public class RaceTrigger extends SimpleCriterionTrigger<RaceTrigger.Instance> {
    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, Races.MOD_ID);
    public static final DeferredHolder<CriterionTrigger<?>, RaceTrigger> RACE = TRIGGERS.register("race", RaceTrigger::new);

    public record Instance(Optional<ContextAwarePredicate> player, List<ResourceLocation> races) implements SimpleCriterionTrigger.SimpleInstance {
        static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                ResourceLocation.CODEC.listOf().fieldOf("races").forGetter(Instance::races)
        ).apply(i, Instance::new));
    }

    public static void register(IEventBus modBus) {
        TRIGGERS.register(modBus);
    }

    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    public void trigger(ServerPlayer player, ResourceLocation race) {
        trigger(player, i -> i.races().contains(race));
    }
}
