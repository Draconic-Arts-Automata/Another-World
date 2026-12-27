package nz.co.draconicartsautomata.tensura_anotherworld.skills;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Combat;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Dominion;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Echo;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Fallen;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Manifest;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Minerals;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Ongoing;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Retribution;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.WorldMap;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.command.SkillsCommands;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.network.PathPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.registry.SkillsEffects;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Holders;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.UltimateTrigger;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Ultimates;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Unlocks;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Skills ({@code docs/design/10-skills.md}): the story's ultimate skills, built into Tensura's own skill system -
 * learned, slotted, toggled and mastered like Tensura's skills, and reached as the story has them ({@link Unlocks}).
 */
public final class Skills {
    public static final String MOD_ID = "tensura_anotherworld";
    public static final DeferredRegister<ManasSkill> SKILLS = DeferredRegister.create(SkillAPI.getSkillRegistryKey(), MOD_ID);

    public Skills(IEventBus modBus) {
        Ultimates.register();
        Minerals.register();
        SKILLS.register(modBus);
        SkillsEffects.register(modBus);
        UltimateTrigger.register(modBus);
        Retribution.register(modBus);
        NeoForge.EVENT_BUS.addListener(Holders::onServerTick);
        // first, so a barrier-breaking blow is marked before any barrier looks at it
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Combat::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Dominion::onDeath);
        NeoForge.EVENT_BUS.addListener(Dominion::onLeave);
        NeoForge.EVENT_BUS.addListener(Dominion::onJoin);
        NeoForge.EVENT_BUS.addListener(Dominion::onServerTick);
        NeoForge.EVENT_BUS.addListener(Retribution::onDamage);
        NeoForge.EVENT_BUS.addListener(Retribution::onDeath);
        NeoForge.EVENT_BUS.addListener(Manifest::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Manifest::onEntityTick);
        NeoForge.EVENT_BUS.addListener(Manifest::onDeath);
        NeoForge.EVENT_BUS.addListener(Ongoing::onServerTick);
        NeoForge.EVENT_BUS.addListener(Ongoing::onStopped);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Fallen::onDeath);
        NeoForge.EVENT_BUS.addListener(Fallen::onDrops);
        NeoForge.EVENT_BUS.addListener(Fallen::onExperience);
        NeoForge.EVENT_BUS.addListener(Fallen::onJoin);
        NeoForge.EVENT_BUS.addListener(Fallen::onConversion);
        NeoForge.EVENT_BUS.addListener(Fallen::onSplit);
        NeoForge.EVENT_BUS.addListener(Echo::onServerTick);
        NeoForge.EVENT_BUS.addListener(Echo::onStopped);
        NeoForge.EVENT_BUS.addListener(WorldMap::onServerTick);
        Echo.register();
        NeoForge.EVENT_BUS.addListener(Unlocks::onPlayerTick);
        Unlocks.register();
        modBus.addListener(PathPayloads::register);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> SkillsCommands.register(event.getDispatcher()));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
