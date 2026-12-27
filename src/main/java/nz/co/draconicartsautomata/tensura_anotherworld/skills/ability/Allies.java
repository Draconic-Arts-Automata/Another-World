package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import com.mojang.authlib.GameProfile;
import io.github.manasmods.tensura.util.SubordinateHelper;
import nz.co.draconicartsautomata.nations.match.Matches;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.PlayerTeam;

import java.util.UUID;

/** Who is on whose side: Tensura's allies, and what follows them. For Tensura a friend's follower is a stranger. */
public final class Allies {
    private Allies() {
    }

    public static boolean isAlly(LivingEntity a, LivingEntity b) {
        if (SubordinateHelper.isAlly(a, b)) return true;
        if (Matches.rivals(a, b)) return false;
        UUID ownerA = SubordinateHelper.getSubordinateOwnerUUID(a), ownerB = SubordinateHelper.getSubordinateOwnerUUID(b);
        if (ownerA == null && ownerB == null) return false;
        LivingEntity leaderA = leader(a, ownerA), leaderB = leader(b, ownerB);
        if (leaderA != null && leaderB != null) return SubordinateHelper.isAlly(leaderA, leaderB);     // parties too
        PlayerTeam team = team(a, ownerA, leaderA);                                                     // one of the two is away
        return team != null && team.isAlliedTo(team(b, ownerB, leaderB));
    }

    /** Whoever {@code e} follows, or itself; null while that player is away. */
    private static LivingEntity leader(LivingEntity e, UUID owner) {
        if (owner == null) return e;
        MinecraftServer server = e.getServer();
        Player player = server == null ? e.level().getPlayerByUUID(owner) : server.getPlayerList().getPlayer(owner);
        return player;
    }

    private static PlayerTeam team(LivingEntity e, UUID owner, LivingEntity leader) {
        if (leader != null) return leader.getTeam();
        MinecraftServer server = e.getServer();
        if (server == null || server.getProfileCache() == null) return null;
        return server.getProfileCache().get(owner).map(GameProfile::getName).map(server.getScoreboard()::getPlayersTeam).orElse(null);
    }
}
