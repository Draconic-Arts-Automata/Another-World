package nz.co.draconicartsautomata.tensura_anotherworld.quests.tensura;

import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.world.TensuraGameRules;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** How far a player is on Tensura's two awakenings, as step ids of the awakening quests. */
public final class Awakening {
    /** Tensura counts soul points in thousandths of a soul. */
    private static final double POINTS_PER_SOUL = 1000;

    private Awakening() {
    }

    public static List<String> steps(ServerPlayer player) {
        List<String> out = new ArrayList<>();
        IExistence e = TensuraStorages.getExistenceFrom(player);
        if (e == null) return out;
        boolean lord = e.isTrueDemonLord();
        if (e.isDemonLordSeed() || lord) out.add("awakening/seed");
        double souls = e.getSoulPoints() / POINTS_PER_SOUL;
        int needed = player.level().getGameRules().getInt(TensuraGameRules.DEMON_LORD_AWAKEN);
        if (e.isDemonLordSeed() && souls > 0 || lord) out.add("awakening/first_soul");
        if (e.isDemonLordSeed() && souls >= needed || e.getHarvestTick() > 0 || lord) out.add("awakening/souls");
        if (e.getHarvestTick() > 0 || lord) out.add("awakening/festival");
        if (lord) out.add("awakening/demon_lord");
        if (e.isHeroEgg() || e.isTrueHero()) out.add("awakening/hero_egg");
        if (e.isTrueHero()) out.add("awakening/true_hero");
        return out;
    }
}
