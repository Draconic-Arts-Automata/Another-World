package nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Advancement criterion {@code tensura_anotherworld:ultimate}: the player learned an ultimate skill - one of the listed
 * ones, or any when the list is left out. What the Ultimate Skills quests wait on.
 * <pre>{@code { "trigger": "tensura_anotherworld:ultimate", "conditions": { "skills": ["raphael", "uriel"] } }}</pre>
 */
public class UltimateTrigger extends SimpleCriterionTrigger<UltimateTrigger.Instance> {
    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, Skills.MOD_ID);
    public static final DeferredHolder<CriterionTrigger<?>, UltimateTrigger> ULTIMATE = TRIGGERS.register("ultimate", UltimateTrigger::new);

    /** {@code skills}: ultimate ids without the namespace (as {@link UltimateDef#id()}); empty = any ultimate. */
    public record Instance(Optional<ContextAwarePredicate> player, List<String> skills) implements SimpleCriterionTrigger.SimpleInstance {
        static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Codec.STRING.listOf().optionalFieldOf("skills", List.of()).forGetter(Instance::skills)
        ).apply(i, Instance::new));
    }

    public static void register(IEventBus modBus) {
        TRIGGERS.register(modBus);
    }

    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    public void trigger(ServerPlayer player, String ultimate) {
        trigger(player, i -> i.skills().isEmpty() || i.skills().contains(ultimate));
    }
}
