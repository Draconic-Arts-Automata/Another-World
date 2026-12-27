package nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate;

import com.mojang.logging.LogUtils;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.Skills;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * The Tensura skills an ultimate carries. They are learned while the ultimate is held - as Tensura temporary skills
 * that never run out ({@link #GRANTED}): at full mastery, not copyable, plunderable or lockable on their own - and
 * forgotten with it. A skill the creature already has is left alone (and not taken away later).
 */
public final class Components {
    /** Remove time of a carried skill: negative = temporary but never counting down (ManasCore counts only above 0). */
    public static final int GRANTED = -42;
    private static final String TAG = "SkillsGranted";
    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<ResourceLocation> MISSING = new HashSet<>();

    private Components() {
    }

    /** Learns any carried skill the creature lacks, noting which ones this ultimate gave. */
    static void ensure(LivingEntity entity, ManasSkillInstance ultimate, UltimateDef def) {
        Skills storage = SkillAPI.getSkillsFrom(entity);
        CompoundTag tag = ultimate.getOrCreateTag();
        ListTag granted = tag.getList(TAG, Tag.TAG_STRING);
        boolean changed = false;
        for (ResourceLocation id : def.components) {
            ManasSkill skill = SkillAPI.getSkillRegistry().get(id);
            if (skill == null) {
                if (MISSING.add(id)) LOG.warn("skills: {} carries {}, which isn't registered", def.id, id);
                continue;
            }
            if (storage.getSkill(skill).isPresent()) continue;
            ManasSkillInstance carried = skill.createDefaultInstance();
            carried.setRemoveTime(GRANTED);
            carried.setMastery(skill.getMaxMastery());
            if (storage.learnSkill(carried, null)) {
                granted.add(StringTag.valueOf(id.toString()));
                changed = true;
            }
        }
        if (changed) {
            tag.put(TAG, granted);
            ultimate.markDirty();
        }
    }

    /** Forgets the skills this ultimate gave (still carried ones only - not if the creature has since earned them). */
    static void release(LivingEntity entity, ManasSkillInstance ultimate) {
        Skills storage = SkillAPI.getSkillsFrom(entity);
        ListTag granted = ultimate.getOrCreateTag().getList(TAG, Tag.TAG_STRING);
        for (int i = 0; i < granted.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(granted.getString(i));
            if (id == null) continue;
            Optional<ManasSkillInstance> have = storage.getSkill(id);
            if (have.isPresent() && have.get().getRemoveTime() == GRANTED) storage.forgetSkill(id);
        }
        ultimate.getOrCreateTag().remove(TAG);
    }

    /** Names of the carried skills, for the overview. */
    static Component names(UltimateDef def) {
        MutableComponent out = Component.empty();
        boolean first = true;
        for (ResourceLocation id : def.components) {
            ManasSkill skill = SkillAPI.getSkillRegistry().get(id);
            if (skill == null || skill.getName() == null) continue;
            if (!first) out.append(", ");
            out.append(skill.getName());
            first = false;
        }
        return out;
    }
}
