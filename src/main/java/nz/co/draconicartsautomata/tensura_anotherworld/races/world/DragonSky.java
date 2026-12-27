package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The storm that hangs about the storm dragon, and the snow about the frost dragon: those near see it, whatever the world's weather is.
 * Only their sight of it changes, nobody else's, and it fades as they leave.
 */
public final class DragonSky {
    private static final int EVERY = 10;
    private static final float STEP = 0.08F;

    private static final class Sky {
        float storm, dark;
        long until;
        ServerLevel level;
    }

    private static final Map<UUID, Sky> SKIES = new HashMap<>();

    private DragonSky() {
    }

    public static void register(IEventBus bus) {
        bus.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % EVERY == 0) step(player);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> SKIES.remove(event.getEntity().getUUID()));
    }

    /** That dragon's weather is over this player for the next moments, if it has one. */
    public static void hold(ServerPlayer player, DragonKind kind) {
        if (kind != DragonKind.STORM && kind != DragonKind.FROST) return;
        Sky sky = SKIES.computeIfAbsent(player.getUUID(), id -> new Sky());
        sky.until = player.level().getGameTime() + 40;
        sky.dark = kind == DragonKind.STORM ? 0.8F : 0;
    }

    /** Whether the storm dragon's storm is over them. */
    static boolean under(ServerPlayer player) {
        Sky sky = SKIES.get(player.getUUID());
        return sky != null && sky.dark > 0 && sky.storm > 0.5F;
    }

    private static void step(ServerPlayer player) {
        Sky sky = SKIES.get(player.getUUID());
        if (sky == null) return;
        ServerLevel level = player.serverLevel();
        if (sky.level != level) sky.storm = 0;                            // another world has its own sky
        sky.level = level;
        sky.storm = Mth.clamp(sky.storm + (sky.until > level.getGameTime() ? STEP : -STEP), 0, 1);
        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, Math.max(sky.storm, level.getRainLevel(1))));
        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, Math.max(sky.storm * sky.dark, level.getThunderLevel(1))));
        if (sky.storm == 0) SKIES.remove(player.getUUID());
    }
}
