package nz.co.draconicartsautomata.tensura_anotherworld.story.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.Hollow;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

/** The night the Hollow come to the player's town: three waves, and one name fewer in the morning. */
final class Siege {
    /** Oszra has been told to sound the horn at nightfall. */
    static final String HORN = "horn";
    private static final int WAVES = 3;
    private static final int WAVE_TICKS = 20 * 150;
    private static final int REST = 20 * 8;
    private static final Map<UUID, Siege> RUNNING = new HashMap<>();

    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("message.tensura_anotherworld.story.siege"), BossEvent.BossBarColor.WHITE,
            BossEvent.BossBarOverlay.NOTCHED_6);
    private final List<Hollow> foes = new ArrayList<>();
    private final BlockPos at;
    private final Level level;
    private int wave;
    private int size = 1;
    private int ticks = REST;

    private Siege(ServerPlayer p) {
        at = p.blockPosition();
        level = p.level();
        bar.addPlayer(p);
    }

    static boolean running(ServerPlayer p) {
        return RUNNING.containsKey(p.getUUID());
    }

    static void clear() {
        RUNNING.clear();
    }

    static void arm(ServerPlayer p) {
        Teller.state(p).flags.add(HORN);
        p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.story." + (night(p.serverLevel()) ? "horn_now" : "horn_armed")).withStyle(ChatFormatting.GOLD));
    }

    /** Dark enough for the Hollow and for the lantern; always, where there is no day. */
    static boolean night(ServerLevel level) {
        long t = level.getDayTime() % 24000L;
        return level.dimensionType().hasFixedTime() || t >= 13000L && t < 22800L;
    }

    /** The night is over, the way it is after everyone has slept. */
    static void dawn(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (level.dimension() == Level.OVERWORLD && night(level) && level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) {
            long t = level.getDayTime();
            level.setDayTime(t - t % 24000L + 23200L);
        }
    }

    static void tick(ServerPlayer p) {
        Siege s = RUNNING.get(p.getUUID());
        if (s != null) {
            s.step(p);
        } else if (p.tickCount % 20 == 0 && p.isAlive() && !p.isSpectator() && Teller.state(p).flags.contains(HORN) && night(p.serverLevel()) && Teller.nearHome(p)) {
            RUNNING.put(p.getUUID(), new Siege(p));
            Teller.title(p, Component.translatable("message.tensura_anotherworld.story.siege.title"), Component.translatable("message.tensura_anotherworld.story.siege.under"));
            p.playNotifySound(SoundEvents.RAID_HORN.value(), net.minecraft.sounds.SoundSource.HOSTILE, 64.0F, 0.9F);
        }
    }

    private void step(ServerPlayer p) {
        if (p.level() != level || !at.closerToCenterThan(p.position(), 96)) {
            lost(p);
            return;
        }
        foes.removeIf(Entity::isRemoved);
        bar.setProgress(Math.clamp(wave == 0 ? 1.0F : foes.size() / (float) size, 0.0F, 1.0F));
        ticks--;
        if (!foes.isEmpty() && ticks > 0) {
            return;
        }
        if (!foes.isEmpty() || wave > 0 && ticks > REST) {
            foes.forEach(Hollow::fade);
            foes.clear();
            ticks = wave == WAVES ? 0 : REST;
        }
        if (ticks > 0) {
            return;
        }
        if (wave == WAVES) {
            won(p);
            return;
        }
        wave++;
        bar.setName(Component.translatable("message.tensura_anotherworld.story.siege.wave", wave, WAVES));
        for (int i = 0; i < 3 + wave * 2; i++) {
            BlockPos spot = Teller.stand(p.serverLevel(), p.blockPosition(), 14, 24, p.getRandom());
            if (spot != null) {
                foes.add(Hollow.rise(p.serverLevel(), spot, p));
            }
        }
        size = Math.max(1, foes.size());
        ticks = WAVE_TICKS;
        p.playNotifySound(SoundEvents.SOUL_ESCAPE.value(), net.minecraft.sounds.SoundSource.HOSTILE, 3.0F, 0.5F);
    }

    private void won(ServerPlayer p) {
        end(p);
        dawn(p);
        StoryState s = Teller.state(p);
        s.flags.remove(HORN);
        s.held.add("event siege");
        s.wait = 6;
        p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.story.siege.won").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        p.playNotifySound(SoundEvents.BELL_RESONATE, net.minecraft.sounds.SoundSource.NEUTRAL, 2.0F, 0.6F);
    }

    static void lost(ServerPlayer p) {
        Siege s = RUNNING.get(p.getUUID());
        if (s != null) {
            s.end(p);
            Teller.state(p).flags.remove(HORN);
            p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.story.siege.lost").withStyle(ChatFormatting.GRAY));
        }
    }

    private void end(ServerPlayer p) {
        RUNNING.remove(p.getUUID());
        bar.removeAllPlayers();
        foes.forEach(Hollow::fade);
    }
}
