package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import io.github.manasmods.tensura.ability.magic.summon.SummonDaemonMagic;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.SummonsConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.core.Strength;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A stranger who calls a demon in the dark near a player, with two animals as the offering. The rite can be broken by hurting
 * them. When it isn't, the demon obeys and is sent at the player, or is too strong for its caller and turns on them first.
 * Our own invention; the offering and the hold on a demon follow Tensura's Summon Daemon.
 */
public final class NightCallers {
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Races.id("summons/night_caller"));
    private static final int FROM = 14_000;
    private static final int UNTIL = 21_000;
    private static final double HEARD = 64;
    private static final int LINGERS = 180;
    private static final List<Scene> SCENES = new ArrayList<>();
    private static final Map<UUID, Long> ROLLED = new HashMap<>();

    private NightCallers() {
    }

    private static final class Scene {
        private final ServerLevel level;
        private final PersonEntity caller;
        private final List<Mob> offering = new ArrayList<>();
        private Rite rite;
        @Nullable
        private Mob demon;
        private int since;
        private boolean looted;

        private Scene(ServerLevel level, PersonEntity caller) {
            this.level = level;
            this.caller = caller;
        }
    }

    static void second(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long time = level.getDayTime() % 24_000;
        if (time >= FROM && time < UNTIL && SummonsConfig.NIGHT_CALLER.get() > 0) {
            long day = level.getDayTime() / 24_000;
            for (ServerPlayer player : level.players()) {
                // Everybody has their own moment of the night
                if (time >= FROM + Math.floorMod(player.getUUID().getLeastSignificantBits() + day * 977, 5_000L)
                    && !Long.valueOf(day).equals(ROLLED.put(player.getUUID(), day))
                    && player.gameMode.isSurvival() && player.getData(Calls.HOME).isEmpty() && EnergyHelper.getMaxEP(player) >= SummonsConfig.NIGHT_LEAST.get()
                    && player.getRandom().nextDouble() < SummonsConfig.NIGHT_CALLER.get()) {
                    begin(player);
                }
            }
        }
        for (Scene s : List.copyOf(SCENES)) {
            if (second(s)) {
                SCENES.remove(s);
            }
        }
    }

    static void clear() {
        SCENES.clear();
        ROLLED.clear();
    }

    /** Starts one near {@code player}; false if there is no open ground. */
    public static boolean begin(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos at = null;
        for (int i = 0; i < 6 && (at == null || !level.canSeeSky(at)); i++) {
            at = Ground.near(level, player.position(), 22, 36);
        }
        BlockPos stands = at == null || !level.canSeeSky(at) ? null : Ground.near(level, Vec3.atBottomCenterOf(at), 3.5, 5);
        if (stands == null) {
            return false;
        }
        PersonEntity caller = Callers.person(level, "tensura_anotherworld:human", stands, true);
        if (caller == null) {
            return false;
        }
        caller.setCustomName(Component.translatable("entity.tensura_anotherworld.night_caller"));
        PersonEntity.fighter(caller, true);
        Callers.health(caller, 40);
        Scene s = new Scene(level, caller);
        for (int i = 0; i < 2; i++) {
            BlockPos lies = Ground.near(level, Vec3.atBottomCenterOf(at), 1, 2.6);
            Mob animal = lies == null ? null : (i == 0 ? EntityType.SHEEP : EntityType.GOAT).create(level);
            if (animal != null) {
                animal.moveTo(lies.getX() + 0.5, lies.getY(), lies.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
                animal.setNoAi(true);
                animal.setHealth(2F);
                Passing.mark(animal);
                level.addFreshEntity(animal);
                s.offering.add(animal);
            }
        }
        double ep = level.players().stream().filter(p -> p.distanceToSqr(player) < HEARD * HEARD).mapToDouble(EnergyHelper::getMaxEP).max().orElse(0);
        s.rite = Rite.begin(caller, Kin.DEMON, Strength.demonFor(ep), at, SummonsConfig.NIGHT_RITE.get() * 20 - Rite.RISING)
            .done(demon -> risen(s, demon)).broken(() -> broken(s));
        SCENES.add(s);
        tell(s, "message.tensura_anotherworld.night_caller.begins", ChatFormatting.DARK_PURPLE);
        return true;
    }

    private static void risen(Scene s, Mob demon) {
        s.demon = demon;
        double called = EnergyHelper.getMaxEP(demon);
        for (Mob animal : s.offering) {
            if (animal.isAlive()) {
                // What the offering gives it: a quarter more for each
                Rite.scale(demon, Attributes.MAX_HEALTH, 1.25);
                s.level.sendParticles(ParticleTypes.SOUL, animal.getX(), animal.getY() + 0.5, animal.getZ(), 12, 0.3, 0.3, 0.3, 0.03);
                Passing.vanish(animal);
            }
        }
        demon.setHealth(demon.getMaxHealth());
        boolean holds = s.level.getRandom().nextDouble() >= SummonsConfig.OVERREACH.get();
        EnergyHelper.setMaxMagicule(s.caller, Strength.caller(called, SummonDaemonMagic.CONFIG.obeyMultiplier, holds));
        if (Rite.holds(s.caller, demon, true)) {
            Rite.bind(demon, s.caller, LINGERS);
            tell(s, "message.tensura_anotherworld.night_caller.obeys", ChatFormatting.RED);
        } else {
            Rite.loose(demon, s.caller);
            tell(s, "message.tensura_anotherworld.night_caller.turns", ChatFormatting.RED);
        }
    }

    private static void broken(Scene s) {
        s.offering.forEach(a -> {
            // They only lay there for the rite
            a.setNoAi(false);
            a.setHealth(a.getMaxHealth());
            a.removeTag(Passing.TAG);
        });
        tell(s, "message.tensura_anotherworld.night_caller.broken", ChatFormatting.GOLD);
        for (ServerPlayer p : s.level.players()) {
            if (p.distanceToSqr(s.caller) < 32 * 32) {
                Milestones.award(p, "summons/broke_rite");
            }
        }
    }

    private static boolean second(Scene s) {
        if (!s.rite.over()) {
            return false;
        }
        s.since++;
        boolean demonGone = s.demon == null || !s.demon.isAlive() || s.demon.isRemoved();
        boolean callerGone = !s.caller.isAlive() || s.caller.isRemoved();
        ServerPlayer near = nearest(s);
        if (near != null) {
            if (!demonGone && (s.demon.getTarget() == null || !s.demon.getTarget().isAlive())) {
                boolean loose = !s.demon.getTags().contains(Passing.SERVES);
                Passing.attack(s.demon, loose && !callerGone ? s.caller : near);
            }
            if (!callerGone && (s.caller.getTarget() == null || !s.caller.getTarget().isAlive())) {
                Passing.attack(s.caller, near);
            }
        }
        if (demonGone && callerGone) {
            return true;
        }
        if (s.since > LINGERS || near == null && s.since > 20) {
            Passing.vanish(s.caller);
            if (s.demon != null) {
                Passing.vanish(s.demon);
            }
            return true;
        }
        return false;
    }

    @Nullable
    private static ServerPlayer nearest(Scene s) {
        ServerPlayer best = null;
        for (ServerPlayer p : s.level.players()) {
            if (p.gameMode.isSurvival() && p.isAlive() && p.distanceToSqr(s.caller) < 48 * 48
                && (best == null || p.distanceToSqr(s.caller) < best.distanceToSqr(s.caller))) {
                best = p;
            }
        }
        return best;
    }

    /** A blow from a player breaks the rite. */
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0 && event.getSource().getEntity() instanceof ServerPlayer) {
            SCENES.stream().filter(s -> s.caller == event.getEntity()).findFirst().ifPresent(s -> s.rite.stop());
        }
    }

    static void onDeath(LivingDeathEvent event) {
        for (Scene s : SCENES) {
            if (s.caller == event.getEntity() && !s.looted) {
                s.looted = true;
                LootParams params = new LootParams.Builder(s.level).create(LootContextParamSets.EMPTY);
                s.level.getServer().reloadableRegistries().getLootTable(LOOT).getRandomItems(params).forEach(s.caller::spawnAtLocation);
            }
        }
    }

    private static void tell(Scene s, String key, ChatFormatting style) {
        for (ServerPlayer p : s.level.players()) {
            if (p.distanceToSqr(s.caller) < HEARD * HEARD) {
                p.sendSystemMessage(Component.translatable(key).withStyle(style));
            }
        }
    }
}
