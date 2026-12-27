package nz.co.draconicartsautomata.tensura_anotherworld.races.race;

import com.mojang.datafixers.util.Pair;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.config.race.RaceConfig;
import io.github.manasmods.tensura.race.template.DefaultRace;
import io.github.manasmods.tensura.race.template.EvolutionRequirement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.SpiritWorld;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * One of our races, played from its {@link Spec} on Tensura's race template - so Tensura's race screen, evolution
 * screen, existence stats and Rebirth treat it like one of Tensura's own.
 */
public class LineRace extends DefaultRace {
    private final Spec spec;

    public LineRace(Spec spec) {
        super(spec.difficulty);
        this.spec = spec;
        applyDefaultAttributeModifiers();
    }

    public Spec spec() {
        return spec;
    }

    @Override
    public RaceConfig.Default getDefaultConfig() {
        return spec.stats;
    }

    static List<ManasRace> resolve(List<String> ids) {
        List<ManasRace> out = new ArrayList<>(ids.size());
        for (String id : ids) {
            ManasRace race = RaceAPI.getRaceRegistry().get(ResourceLocation.parse(id));
            if (race != null) out.add(race);
        }
        return out;
    }

    @Override
    public List<ManasRace> getNextEvolutions(ManasRaceInstance instance, LivingEntity entity) {
        return resolve(spec.next);
    }

    @Override
    public List<ManasRace> getPreviousEvolutions(ManasRaceInstance instance, LivingEntity entity) {
        return resolve(spec.from);
    }

    @Nullable
    @Override
    public ManasRace getDefaultEvolution(ManasRaceInstance instance, LivingEntity entity) {
        List<ManasRace> next = resolve(spec.next);
        return next.isEmpty() ? null : next.getFirst();
    }

    @Nullable
    @Override
    public ManasRace getAwakeningEvolution(ManasRaceInstance instance, LivingEntity entity) {
        return spec.awakening == null ? null : RaceAPI.getRaceRegistry().get(ResourceLocation.parse(spec.awakening));
    }

    @Nullable
    @Override
    public ManasRace getHarvestFestivalEvolution(ManasRaceInstance instance, LivingEntity entity) {
        return getDefaultEvolution(instance, entity);
    }

    @Override
    public Map<EvolutionRequirement, Float> getEvolutionRequirements(ManasRaceInstance previous, LivingEntity entity) {
        if (spec.requirements.isEmpty()) return super.getEvolutionRequirements(previous, entity);
        Map<EvolutionRequirement, Float> out = new LinkedHashMap<>();
        for (Spec.Req r : spec.requirements) {
            EvolutionRequirement req = switch (r.kind()) {
                case EP -> new EvolutionRequirement.EPRequirement(r.amount());
                case AWAKENED -> new EvolutionRequirement.AwakenRequirement();
                case NAMED -> new EvolutionRequirement.NamedRequirement();
                case CARRYING -> new EvolutionRequirement.ItemCarryingRequirement(item(r.item()), (int) r.amount());
                case CONSUMED -> new EvolutionRequirement.ItemConsumeRequirement(item(r.item()), (int) r.amount());
            };
            out.put(req, r.weight());
        }
        return out;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    @Override
    public List<ManasSkill> getIntrinsicSkills(ManasRaceInstance instance, LivingEntity entity) {
        List<String> ids = new ArrayList<>(spec.skills);
        if (spec.elementStage > 0) Elements.of(instance).ifPresent(a -> a.skills(spec.elementStage).forEach(s -> ids.add("tensura:" + s)));
        List<ManasSkill> out = new ArrayList<>(ids.size());
        for (String id : ids) {
            ManasSkill skill = SkillAPI.getSkillRegistry().get(ResourceLocation.parse(id));
            if (skill != null && !out.contains(skill)) out.add(skill);
        }
        return out;
    }

    @Override
    public Pair<ResourceKey<Level>, BlockState> getRespawnDimension(ManasRaceInstance instance, LivingEntity owner) {
        return spec.spiritBorn ? Pair.of(SpiritWorld.LEVEL, SpiritWorld.platform()) : super.getRespawnDimension(instance, owner);
    }

    @Override
    public void onRaceSet(ManasRaceInstance instance, LivingEntity living) {
        if (spec.elementStage > 0) Elements.onRaceSet(instance, living);
        KeyPowers.remember(instance, spec);
        if (living instanceof ServerPlayer player) RaceTrigger.RACE.get().trigger(player, instance.getRaceId());
    }

    @Override
    public void onActivateAbility(ManasRaceInstance instance, LivingEntity entity) {
        ManasRace like = like();
        // an ability of the stage's own comes before the Tensura race's (which most have none of)
        if (spec.ability != Spec.Ability.NONE) RaceAbilities.activate(spec.ability, spec.abilityStage, instance, entity);
        else if (like != null) like.onActivateAbility(instance, entity);
    }

    /** The Tensura race an in-between stage keeps the ways of, if it is one. */
    @Nullable
    private ManasRace like() {
        return spec.like == null ? null : RaceAPI.getRaceRegistry().get(ResourceLocation.parse(spec.like));
    }

    @Override
    public boolean canTick(ManasRaceInstance instance, LivingEntity entity) {
        ManasRace like = like();
        return like != null ? like.canTick(instance, entity) : super.canTick(instance, entity);
    }

    @Override
    public void onTick(ManasRaceInstance instance, LivingEntity entity) {
        ManasRace like = like();
        if (like != null) like.onTick(instance, entity);
        else super.onTick(instance, entity);
    }

    @Override
    public boolean onBeingTargeted(ManasRaceInstance instance, Changeable<LivingEntity> target, LivingEntity owner) {
        ManasRace like = like();
        return like != null ? like.onBeingTargeted(instance, target, owner) : super.onBeingTargeted(instance, target, owner);
    }

    @Override
    public boolean onAttackEntity(ManasRaceInstance instance, LivingEntity owner, LivingEntity target, DamageSource source, Changeable<Float> amount) {
        if (spec.daemonBane && RaceAbilities.isDaemon(target)) amount.set(amount.get() * RaceAbilities.DAEMON_BANE);
        return true;
    }

    public boolean grove() {
        return spec.grove;
    }
}
