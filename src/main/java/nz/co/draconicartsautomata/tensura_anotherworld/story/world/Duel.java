package nz.co.draconicartsautomata.tensura_anotherworld.story.world;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.Avarel;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.Hollow;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import nz.co.draconicartsautomata.tensura_anotherworld.story.core.Script;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The last night: the lantern is lit, and Avarel comes to it. */
public final class Duel {
    private static final Map<UUID, Avarel> RUNNING = new HashMap<>();

    private Duel() {
    }

    static boolean running(ServerPlayer p) {
        return RUNNING.containsKey(p.getUUID());
    }

    static void clear() {
        RUNNING.clear();
    }

    /** The player used the lantern. */
    public static void light(ServerPlayer p) {
        Script script = Story.script();
        StoryState s = Teller.state(p);
        int at = s.beat.isEmpty() ? 0 : script.index(s.beat);
        int night = script.index("avarel_kneels");
        String no = at < night ? "early" : at > night ? "home" : !Siege.night(p.serverLevel()) ? "day" : !Teller.nearHome(p) ? "far" : null;
        if (no != null) {
            p.displayClientMessage(Component.translatable("message.tensura_anotherworld.story.lantern." + no), true);
            return;
        }
        if (running(p) || s.held.contains("event duel") || s.wait > 0) {
            return;
        }
        ServerLevel level = p.serverLevel();
        BlockPos spot = Teller.stand(level, p.blockPosition(), 9, 14, p.getRandom());
        if (spot == null) {
            p.displayClientMessage(Component.translatable("message.tensura_anotherworld.story.lantern.room"), true);
            return;
        }
        Avarel avarel = Story.AVAREL.get().create(level);
        avarel.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.0F, 0.0F);
        avarel.come(p, p.position());
        level.addFreshEntity(avarel);
        RUNNING.put(p.getUUID(), avarel);
        level.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, 0.8F);
        level.playSound(null, spot, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 1.5F, 0.6F);
        Teller.title(p, Story.name("avarel"), Component.translatable("message.tensura_anotherworld.story.duel.under"));
    }

    static void tick(ServerPlayer p) {
        Avarel a = RUNNING.get(p.getUUID());
        if (a == null) {
            return;
        }
        StoryState s = Teller.state(p);
        if (a.kneels()) {
            if (s.held.add("event duel")) {
                Teller.hollows(p, 64.0).forEach(Hollow::fade);
                s.wait = 2;
            }
        } else if (a.isRemoved() || a.level() != p.level() || a.distanceToSqr(p) > 64 * 64) {
            lost(p);
        }
    }

    static void lost(ServerPlayer p) {
        Avarel a = RUNNING.remove(p.getUUID());
        if (a != null && !Teller.state(p).held.contains("event duel")) {
            a.leave();
            Teller.hollows(p, 64.0).forEach(Hollow::fade);
            p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.story.duel.lost").withStyle(ChatFormatting.GRAY));
        } else if (a != null) {
            a.leave();
        }
    }

    /** The last words are said: the names fly home. */
    static void over(ServerPlayer p) {
        Avarel a = RUNNING.remove(p.getUUID());
        Siege.dawn(p);
        Vec3 at = a == null ? p.position() : a.position();
        if (a != null) {
            a.leave();
        }
        ServerLevel level = p.serverLevel();
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.2, at.z, 260, 0.4, 0.9, 0.4, 0.35);
        level.sendParticles(ParticleTypes.ENCHANT, at.x, at.y + 2.5, at.z, 300, 4.0, 2.0, 4.0, 1.0);
        level.playSound(null, BlockPos.containing(at), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 3.0F, 0.7F);
        level.playSound(null, BlockPos.containing(at), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 3.0F, 1.0F);
    }
}
