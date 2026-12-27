package nz.co.draconicartsautomata.tensura_anotherworld.skills.client;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Lives;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.UltimateSkill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;

/** Asmodeus's sight: while it is on, every creature near bears its life over its head, green to red, seen through walls as name tags are. */
final class LifeSightLayer {
    /** How far the local player sees life; 0 without the sight. */
    private static double range;

    private LifeSightLayer() {
    }

    static void onTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            range = 0;
            return;
        }
        if (player.tickCount % 20 != 0) return;
        range = 0;
        for (ManasSkillInstance i : SkillAPI.getSkillsFrom(player).getLearnedSkills()) {
            if (!i.isToggled() || !(i.getSkill() instanceof UltimateSkill ultimate)) continue;
            for (Object p : ultimate.def().passives()) if (p instanceof Lives.LifeSight sight) range = Math.max(range, sight.range());
        }
    }

    static void onNameTag(RenderNameTagEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (range <= 0 || player == null || !(event.getEntity() instanceof LivingEntity e) || e == player || !e.isAlive() || e.distanceTo(player) > range) return;
        float share = Mth.clamp(e.getHealth() / e.getMaxHealth(), 0, 1);
        MutableComponent life = Component.literal("\u2764 " + Mth.ceil(e.getHealth()) + " / " + Mth.ceil(e.getMaxHealth())).withColor(Mth.hsvToRgb(share / 3, 0.75F, 1));
        boolean named = e.shouldShowName() || e.hasCustomName();
        event.setContent(named ? Component.empty().append(event.getContent()).append(" ").append(life) : life);
        event.setCanRender(TriState.TRUE);
    }
}
