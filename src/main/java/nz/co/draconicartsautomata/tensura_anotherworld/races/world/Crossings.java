package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.Rings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Players on their way to a landing in the Spirit World. Its land is made as it is looked at, and one tick can't wait
 * for that: the search asks for a few chunks at a time, looks at them in the same order as ever once they are there,
 * and takes the player across when the landing and the land around it stand. One who logs out, dies, changes dimension
 * or walks away from the gate meanwhile is let go.
 */
final class Crossings {
    /** Keeps the land of a crossing loaded; one ticket a traveller, so two may look at the same chunk. */
    private static final TicketType<UUID> TICKET = TicketType.create("tensura_anotherworld_crossing", UUID::compareTo);
    /** How far out land is looked for, how many chunks are asked for ahead, how far one may step from the gate, and the longest it may take. */
    private static final int RADIUS = 128, AHEAD = 6, STRAY = 8, LONGEST = 60 * 20;
    private static final Map<UUID, Crossing> CROSSINGS = new HashMap<>();

    private Crossings() {
    }

    static boolean crossing(ServerPlayer player) {
        return CROSSINGS.containsKey(player.getUUID());
    }

    /** Looks for a landing near {@code near}, then hands it to {@code arrive}. {@code gate}: the player must stay by it. */
    static void start(ServerPlayer player, ServerLevel to, BlockPos near, boolean gate, Consumer<BlockPos> arrive) {
        if (!crossing(player)) CROSSINGS.put(player.getUUID(), new Crossing(player, to, near, gate, arrive));
    }

    static void tick() {
        for (Crossing c : List.copyOf(CROSSINGS.values())) {
            BlockPos landing = null;
            boolean over = c.lost();
            if (!over) {
                landing = c.look();
                over = landing != null;
            }
            if (!over) continue;
            CROSSINGS.remove(c.player.getUUID());
            // the land is still held while the player is taken there
            try {
                if (landing != null) c.arrive.accept(landing);
            } finally {
                c.release();
            }
        }
    }

    static void clear() {
        CROSSINGS.clear();
    }

    private static final class Crossing {
        private static final List<Rings.Offset> ORDER = Rings.outward(RADIUS, 16);
        private final ServerPlayer player;
        private final ServerLevel to;
        private final BlockPos near;
        private final boolean gate;
        private final Consumer<BlockPos> arrive;
        private final ResourceKey<Level> from;
        private final Vec3 stood;
        private final Set<ChunkPos> held = new HashSet<>();
        private int next, age;
        /** The landing, once found; {@code raised} if no land was near and a platform is to be made there. */
        @Nullable
        private BlockPos found;
        private boolean raised;

        Crossing(ServerPlayer player, ServerLevel to, BlockPos near, boolean gate, Consumer<BlockPos> arrive) {
            this.player = player;
            this.to = to;
            this.near = near;
            this.gate = gate;
            this.arrive = arrive;
            from = player.level().dimension();
            stood = player.position();
        }

        /** Whether the traveller is gone (or the gate gives up). */
        boolean lost() {
            // a respawn or a new login is another player object: the old one is removed
            if (player.isRemoved() || player.hasDisconnected() || !player.isAlive() || player.level().dimension() != from) return true;
            if (gate && player.position().distanceToSqr(stood) > STRAY * STRAY) {
                player.displayClientMessage(Component.translatable("message.tensura_anotherworld.gate_left"), true);
                return true;
            }
            if (++age > LONGEST) {
                player.displayClientMessage(Component.translatable("message.tensura_anotherworld.gate_failed"), true);
                return true;
            }
            if (gate && age % 10 == 1) {
                player.serverLevel().sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1, player.getZ(), 20, 0.4, 0.6, 0.4, 0.2);
            }
            return false;
        }

        /** One tick of looking; the landing, when it and the land around it stand. */
        @Nullable
        BlockPos look() {
            while (found == null && next < ORDER.size()) {
                for (int i = next; i < Math.min(ORDER.size(), next + AHEAD); i++) hold(new ChunkPos(at(i)));
                BlockPos at = at(next);
                ChunkPos chunk = new ChunkPos(at);
                if (to.getChunkSource().getChunkNow(chunk.x, chunk.z) == null) return null;       // not made yet: next tick
                int y = to.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
                if (y > to.getMinBuildHeight() + 1) {
                    found = new BlockPos(at.getX(), y, at.getZ());
                } else {
                    next++;
                    drop(chunk);
                }
            }
            if (found == null) {
                found = new BlockPos(near.getX(), SpiritWorld.PLATFORM_Y, near.getZ());
                raised = true;
            }
            // the chunks around it: the gate and the platform reach into them, and the player arrives among them
            ChunkPos middle = new ChunkPos(found);
            boolean ready = true;
            for (int x = middle.x - 1; x <= middle.x + 1; x++) for (int z = middle.z - 1; z <= middle.z + 1; z++) {
                hold(new ChunkPos(x, z));
                ready &= to.getChunkSource().getChunkNow(x, z) != null;
            }
            if (!ready) return null;
            if (raised) SpiritWorld.raise(to, found);
            return found;
        }

        private BlockPos at(int i) {
            return near.offset(ORDER.get(i).x(), 0, ORDER.get(i).z());
        }

        private void hold(ChunkPos chunk) {
            if (held.add(chunk)) to.getChunkSource().addRegionTicket(TICKET, chunk, 0, player.getUUID());
        }

        private void drop(ChunkPos chunk) {
            if (held.remove(chunk)) to.getChunkSource().removeRegionTicket(TICKET, chunk, 0, player.getUUID());
        }

        void release() {
            for (Iterator<ChunkPos> i = held.iterator(); i.hasNext(); i.remove()) {
                to.getChunkSource().removeRegionTicket(TICKET, i.next(), 0, player.getUUID());
            }
        }
    }
}
