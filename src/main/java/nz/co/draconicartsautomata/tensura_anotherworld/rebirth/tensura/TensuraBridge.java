package nz.co.draconicartsautomata.tensura_anotherworld.rebirth.tensura;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.item.misc.ResetScrollItem;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every call into Tensura / ManasCore goes through here, so an API change touches one file. */
public final class TensuraBridge {
    private static final ResourceLocation BONUS = ResourceLocation.fromNamespaceAndPath("tensura_anotherworld", "soul_grade");

    private TensuraBridge() {
    }

    public static double maxEp(ServerPlayer player) {
        return EnergyHelper.getMaxEP(player);
    }

    /**
     * Whether a skill is the player's own. Borrowed ones (carried by an ultimate, given for a time) are Tensura's
     * temporary skills; an own skill boosted for a time is temporary too, but remembers it was permanent.
     * One still being learned (mastery below zero, as a newcomer holds the resistances) isn't theirs yet.
     */
    private static boolean own(ManasSkillInstance s) {
        return s.getMastery() >= 0 && (!s.isTemporarySkill() || s.getTag() != null && s.getTag().getInt("OldRemoval") == -1);
    }

    /** Ids of the skills the player has learned as their own. */
    public static List<String> skills(ServerPlayer player) {
        List<String> out = new ArrayList<>();
        for (ManasSkillInstance s : SkillAPI.getSkillsFrom(player).getLearnedSkills()) if (own(s)) out.add(s.getSkillId().toString());
        return out;
    }

    /** Learned skills of their own: id -> display name, in learning order. */
    public static Map<String, Component> skillNames(ServerPlayer player) {
        Map<String, Component> out = new LinkedHashMap<>();
        for (ManasSkillInstance s : SkillAPI.getSkillsFrom(player).getLearnedSkills()) if (own(s)) out.put(s.getSkillId().toString(), s.getSkill().getName());
        return out;
    }

    /** A skill's name, held or not; its id if there is no such skill (its mod is gone). */
    public static Component skillName(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        ManasSkill skill = rl == null ? null : SkillAPI.getSkillRegistry().get(rl);
        Component name = skill == null ? null : skill.getName();
        return name == null ? Component.literal(id) : name;
    }

    /** Saves the given skills (with their mastery etc.) so they can be given back after a reset. */
    public static List<CompoundTag> snapshot(ServerPlayer player, List<String> ids) {
        List<CompoundTag> out = new ArrayList<>();
        for (String id : ids) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null) continue;
            SkillAPI.getSkillsFrom(player).getSkill(rl).filter(TensuraBridge::own).ifPresent(s -> out.add(s.toNBT()));
        }
        return out;
    }

    /** Tensura's full reset (the Reset Scroll's): race, skills, EP, statistics. Race selection opens again. */
    public static void resetEverything(ServerPlayer player) {
        ResetScrollItem.resetEverything(player);
    }

    public static void restore(ServerPlayer player, List<CompoundTag> skills) {
        var storage = SkillAPI.getSkillsFrom(player);
        for (CompoundTag tag : skills) {
            try {
                storage.learnSkill(ManasSkillInstance.fromNBT(tag));
            } catch (RuntimeException ignored) {
                // a skill whose mod is gone can't come back
            }
        }
        storage.markDirty();
    }

    /** Sets the permanent grade bonus on max magicules and max aura ({@code bonus} 0.1 = +10 %). */
    public static void applyBonus(ServerPlayer player, double bonus) {
        apply(player, TensuraAttributes.MAX_MAGICULE, bonus);
        apply(player, TensuraAttributes.MAX_AURA, bonus);
    }

    private static void apply(ServerPlayer player, Holder<Attribute> attribute, double bonus) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(BONUS);
        if (bonus > 0) instance.addPermanentModifier(new AttributeModifier(BONUS, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }
}
