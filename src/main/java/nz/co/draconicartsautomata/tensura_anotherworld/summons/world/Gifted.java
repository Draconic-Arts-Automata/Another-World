package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nz.co.draconicartsautomata.nations.match.Matches;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.nations.world.RivalDiplomacy;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.SummonsConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.core.Strength;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

/** People who can summon, and do so when a fight comes to them. Who can is decided by who they are, so it never changes. */
public final class Gifted {
    /** Tensura's own peoples who may summon once they have a name or fight in a raid. */
    private static final TagKey<EntityType<?>> PEOPLES = TagKey.create(Registries.ENTITY_TYPE, Races.id("summoners"));
    private static final String RESTS_UNTIL = "tensura_anotherworld.summons_again";
    private static final int CASTING = 60;
    private static final double SEES = 14;
    private static final long GIFT = 0x51;
    private static final long KIND = 0x52;
    private static final long MASTER = 0x53;
    private static final List<Serving> SERVING = new ArrayList<>();

    private Gifted() {
    }

    private record Serving(Mob mob, Mob caller) {
    }

    /** What this one can call, if anything. */
    public static Optional<Kin> gift(Mob mob) {
        if (Passing.is(mob) || !grown(mob) || !Strength.chosen(bits(mob), GIFT, SummonsConfig.GIFTED.get())) {
            return Optional.empty();
        }
        return Optional.of(kind(people(mob), bits(mob)));
    }

    public static boolean master(Mob mob) {
        return Strength.chosen(bits(mob), MASTER, SummonsConfig.MASTERS.get());
    }

    /** The line on a person's page, if they can summon. */
    public static Optional<Component> note(Mob mob) {
        return gift(mob).map(k -> Component.translatable("screen.tensura_anotherworld.people.summons." + (master(mob) ? "master" : "can"), k.name()));
    }

    private static long bits(Mob mob) {
        return mob.getUUID().getLeastSignificantBits();
    }

    private static boolean grown(Mob mob) {
        return mob instanceof PersonEntity p ? p.hasIdentity() && p.stage().grownUp() : mob.getType().is(PEOPLES) && !mob.isBaby();
    }

    private static String people(Mob mob) {
        String id = mob instanceof PersonEntity p ? p.identity().race() : BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
        return id.substring(id.indexOf(':') + 1);
    }

    /** Majin peoples call demons, those close to nature or the forge the spirits of it, humans mostly spirits. */
    private static Kin kind(String people, long bits) {
        boolean coin = Strength.chosen(bits, KIND, 0.5);
        return switch (people) {
            case "ogre", "orc", "goblin", "insectar" -> Kin.DEMON;
            case "lizardman" -> new Kin(Affinity.WATER);
            case "dryad" -> new Kin(Affinity.EARTH);
            case "dwarf" -> new Kin(coin ? Affinity.EARTH : Affinity.FLAME);
            case "human" -> Strength.chosen(bits, KIND, 0.25) ? Kin.DEMON : any(bits);
            default -> any(bits);
        };
    }

    private static Kin any(long bits) {
        return new Kin(Kin.SPIRITS.get((int) Math.floorMod(bits >>> 7, (long) Kin.SPIRITS.size())));
    }

    static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob mob && mob.level() instanceof ServerLevel level && (mob.tickCount + mob.getId()) % 20 == 0
            && (mob instanceof PersonEntity || mob.getType().is(PEOPLES))) {
            look(level, mob);
        }
    }

    private static void look(ServerLevel level, Mob mob) {
        if (!mob.isAlive() || mob.isNoAi() || mob.isSleeping() || level.getGameTime() < mob.getPersistentData().getLong(RESTS_UNTIL)) {
            return;
        }
        Optional<Kin> kin = gift(mob);
        if (kin.isEmpty() || Matches.fighting(mob) || Rite.casting(mob)) {
            return;
        }
        LivingEntity threat = threat(level, mob);
        if (threat != null && (mob instanceof PersonEntity || belongs(level, mob))) {
            summon(level, mob, kin.get(), master(mob) ? 1 : 0, threat);
        }
    }

    /** Whether one of Tensura's people is somebody's: named, or out on a raid. A wild one doesn't summon. */
    private static boolean belongs(ServerLevel level, Mob mob) {
        if (Passing.existence(mob).getName() != null) {
            return true;
        }
        UUID id = mob.getUUID();
        NationData data = NationData.get(level.getServer());
        for (NationRecord nation : data.all()) {
            if (nation.citizens.containsKey(id)) {
                return true;
            }
        }
        return data.rivals().stream().anyMatch(r -> r.relations.values().stream().anyMatch(rel -> rel.raiders.contains(id)));
    }

    @Nullable
    private static LivingEntity threat(ServerLevel level, Mob mob) {
        LivingEntity target = mob.getTarget();
        if (target != null && target.isAlive() && target.distanceToSqr(mob) < 400) {
            return target;
        }
        LivingEntity by = mob.getLastHurtByMob();
        if (by != null && by.isAlive() && !(by instanceof Player) && mob.tickCount - mob.getLastHurtByMobTimestamp() < 100
            && by.distanceToSqr(mob) < 400) {
            return by;
        }
        return level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(SEES),
                m -> m instanceof Enemy && m.isAlive() && m.getTarget() != null && !m.getTags().contains(Passing.SERVES)
                    && !(m.getTarget() instanceof Enemy) && m.hasLineOfSight(mob))
            .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
    }

    /** Has {@code mob} call something against {@code threat}; false if there is no room for it. */
    public static boolean summon(ServerLevel level, Mob mob, Kin kin, int rank, @Nullable LivingEntity threat) {
        BlockPos at = Ground.near(level, mob.position(), 2, 5);
        if (at == null) {
            return false;
        }
        mob.getPersistentData().putLong(RESTS_UNTIL, level.getGameTime() + SummonsConfig.REST.get() * 20L);
        Rite.begin(mob, kin, rank, at, CASTING).done(called -> {
            Rite.bind(called, mob, SummonsConfig.STAYS.get());
            SERVING.add(new Serving(called, mob));
            if (threat != null && threat.isAlive()) {
                Passing.attack(called, threat);
            }
        });
        return true;
    }

    /** Whether two of them stand on one side: a town's people with all that they called, or raiders with theirs. */
    static boolean friends(LivingEntity a, LivingEntity b) {
        if (!a.getTags().contains(Passing.SERVES) && !b.getTags().contains(Passing.SERVES)) {
            return false;
        }
        Mob one = leader(a);
        Mob other = leader(b);
        return one != null && other != null && raids(one) == raids(other) && one.getTarget() != other && other.getTarget() != one;
    }

    /** Who called it, or the person themselves. */
    @Nullable
    private static Mob leader(LivingEntity e) {
        if (e.getTags().contains(Passing.SERVES)) {
            return SERVING.stream().filter(s -> s.mob == e).map(Serving::caller).findFirst().orElse(null);
        }
        return e instanceof Mob mob && !Passing.is(e) && (e instanceof PersonEntity || raids(mob)) ? mob : null;
    }

    private static boolean raids(Mob mob) {
        return mob.getTags().contains(RivalDiplomacy.RAIDER_TAG);
    }

    static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() != null && friends(event.getEntity(), event.getNewAboutToBeSetTarget())) {
            event.setCanceled(true);
        }
    }

    /** Each second: what was called goes on to the next threat, or home once nothing is left of either. */
    static void second() {
        SERVING.removeIf(s -> !s.mob.isAlive() || s.mob.isRemoved());
        for (Serving s : SERVING) {
            LivingEntity target = s.mob.getTarget();
            boolean idle = target == null || !target.isAlive() || target.distanceToSqr(s.mob) > 1600;
            if (idle && s.caller.isAlive() && s.caller.level() == s.mob.level()) {
                LivingEntity next = threat((ServerLevel) s.mob.level(), s.caller);
                if (next != null && next != s.mob) {
                    Passing.attack(s.mob, next);
                } else {
                    s.mob.setTarget(null);
                    if (s.mob.distanceToSqr(s.caller) > 64) {
                        s.mob.getNavigation().moveTo(s.caller, 1.0);
                    }
                }
            }
        }
    }

    static void clear() {
        SERVING.clear();
    }
}
