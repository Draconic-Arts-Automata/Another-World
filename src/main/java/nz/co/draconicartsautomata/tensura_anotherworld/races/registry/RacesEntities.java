package nz.co.draconicartsautomata.tensura_anotherworld.races.registry;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.WildKind;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.BodyEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.CaravanKobold;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.ElementalEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.ElementalLord;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.InsectSoldier;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.SpiritMerchant;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.TrueDragon;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.WildFolk;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.DragonKind;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Creatures: elementals and their lords, the True Dragons, a queen's insect soldiers, our races in the wild, and the bodies our races are drawn as (Forms draws
 * a player or a person of the race as one; they don't spawn on their own).
 */
public final class RacesEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Races.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<ElementalEntity>> ELEMENTAL = ENTITIES.register("elemental",
            () -> EntityType.Builder.of(ElementalEntity::new, MobCategory.MONSTER).sized(0.6F, 1.8F).fireImmune().clientTrackingRange(8).build("tensura_anotherworld:elemental"));
    public static final DeferredHolder<EntityType<?>, EntityType<ElementalLord>> ELEMENTAL_LORD = ENTITIES.register("elemental_lord",
            () -> EntityType.Builder.of(ElementalLord::new, MobCategory.MONSTER).sized(1.2F, 3.6F).fireImmune().clientTrackingRange(10).build("tensura_anotherworld:elemental_lord"));
    public static final DeferredHolder<EntityType<?>, EntityType<InsectSoldier>> INSECT_SOLDIER = ENTITIES.register("insect_soldier",
            () -> EntityType.Builder.of(InsectSoldier::new, MobCategory.CREATURE).sized(0.9F, 0.6F).clientTrackingRange(8).build("tensura_anotherworld:insect_soldier"));

    public static final DeferredHolder<EntityType<?>, EntityType<CaravanKobold>> CARAVAN_KOBOLD = ENTITIES.register("caravan_kobold", () ->
            EntityType.Builder.<CaravanKobold>of(CaravanKobold::new, MobCategory.MISC).sized(0.5F, 1.3F).clientTrackingRange(10).noSave().build("tensura_anotherworld:caravan_kobold"));

    /** The True Dragons ({@code <kind>_dragon}). */
    public static final Map<DragonKind, DeferredHolder<EntityType<?>, EntityType<TrueDragon>>> DRAGONS = new EnumMap<>(DragonKind.class);

    static {
        for (DragonKind kind : DragonKind.values()) {
            String id = kind.getSerializedName() + "_dragon";
            DRAGONS.put(kind, ENTITIES.register(id, () -> EntityType.Builder.<TrueDragon>of((type, level) -> new TrueDragon(type, level, kind), MobCategory.MISC).sized(5.0F, 4.6F).fireImmune()
                    .clientTrackingRange(16).updateInterval(1).build("tensura_anotherworld:" + id)));
        }
    }

    /** Who trades in a spirit village. */
    public static final DeferredHolder<EntityType<?>, EntityType<SpiritMerchant>> SPIRIT_MERCHANT = ENTITIES.register("spirit_merchant", () ->
            EntityType.Builder.<SpiritMerchant>of(SpiritMerchant::new, MobCategory.MISC).sized(0.6F, 1.8F).fireImmune().clientTrackingRange(8).build("tensura_anotherworld:spirit_merchant"));

    /** The races met in the wild ({@code wild_<name>}). */
    public static final Map<String, WildKind> WILD_KINDS = Map.of("kobold", WildKind.KOBOLD, "pixie", WildKind.PIXIE, "dryad", WildKind.DRYAD,
            "insectar", WildKind.INSECTAR);
    public static final Map<String, DeferredHolder<EntityType<?>, EntityType<WildFolk>>> WILD = new LinkedHashMap<>();

    /** The race bodies, by name: their sizes are the race's own (a pixie a third of a person, a queen taller). */
    public static final Map<String, DeferredHolder<EntityType<?>, EntityType<BodyEntity>>> BODIES = new LinkedHashMap<>();

    static {
        body("kobold", 0.5F, 1.3F);
        body("pixie", 0.4F, 0.7F);
        body("dryad", 0.6F, 1.9F);
        body("beetle_insectar", 0.7F, 1.9F);
        body("mantis_insectar", 0.6F, 2.0F);
        body("wasp_insectar", 0.6F, 1.8F);
        body("ant_insectar", 0.6F, 1.8F);
        body("insect_queen", 0.8F, 2.3F);
        body("insect_lord", 0.8F, 2.2F);
        body("high_kobold", 0.5F, 1.6F);
        body("fairy_noble", 0.4F, 0.8F);
        body("fairy_queen", 0.5F, 1.0F);
        body("elder_dryad", 0.6F, 2.0F);
        body("dryad_sovereign", 0.6F, 2.1F);
        body("greater_beetle_insectar", 0.8F, 2.1F);
        body("greater_mantis_insectar", 0.7F, 2.2F);
        body("greater_wasp_insectar", 0.7F, 2.0F);
        body("greater_ant_insectar", 0.7F, 2.0F);
        body("beast_wolf", 0.8F, 2.3F);
        body("beast_tiger", 0.8F, 2.3F);
        body("beast_bear", 0.8F, 2.3F);
        body("beast_rabbit", 0.8F, 2.3F);
        body("dragon_mode", 1.0F, 2.9F);
        body("ogre_berserker", 0.8F, 2.3F);
        body("mad_ogre", 0.8F, 2.3F);
    }

    static {
        wild("kobold", 0.5F, 1.3F);
        wild("pixie", 0.4F, 0.7F);
        wild("dryad", 0.6F, 1.9F);
        wild("insectar", 0.7F, 1.9F);
    }

    private static void wild(String name, float width, float height) {
        WildKind kind = WILD_KINDS.get(name);
        WILD.put(name, ENTITIES.register("wild_" + name, () -> EntityType.Builder.<WildFolk>of((type, level) -> new WildFolk(type, level, name, kind), MobCategory.CREATURE)
                .sized(width, height).clientTrackingRange(8).build("tensura_anotherworld:wild_" + name)));
    }

    private static void body(String name, float width, float height) {
        Supplier<EntityType<BodyEntity>> type = () -> EntityType.Builder.of(BodyEntity::new, MobCategory.MISC).sized(width, height)
                .clientTrackingRange(8).noSummon().build("tensura_anotherworld:" + name);
        BODIES.put(name, ENTITIES.register(name, type));
    }

    private RacesEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(ELEMENTAL.get(), ElementalEntity.attributes().build());
            event.put(ELEMENTAL_LORD.get(), ElementalLord.attributes().build());
            for (var dragon : DRAGONS.values()) event.put(dragon.get(), TrueDragon.attributes().build());
            event.put(INSECT_SOLDIER.get(), InsectSoldier.attributes().build());
            event.put(SPIRIT_MERCHANT.get(), SpiritMerchant.attributes().build());
            event.put(CARAVAN_KOBOLD.get(), CaravanKobold.attributes().build());
            WILD.forEach((name, type) -> event.put(type.get(), WildFolk.attributes(WILD_KINDS.get(name)).build()));
            for (var body : BODIES.values()) event.put(body.get(), BodyEntity.attributes().build());
        });
        modBus.addListener((RegisterSpawnPlacementsEvent event) -> {
            event.register(ELEMENTAL.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
            for (var wild : WILD.values()) event.register(wild.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (type, level, reason, pos, random) -> Mob.checkMobSpawnRules(type, level, reason, pos, random), RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
    }
}
