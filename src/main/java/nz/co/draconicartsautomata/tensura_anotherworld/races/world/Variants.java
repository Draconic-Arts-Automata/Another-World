package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillHelper;
import io.github.manasmods.tensura.ability.TensuraSkillInstance;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.network.RacesPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Variants of Tensura's creatures ({@code tensura_anotherworld:has_variants}): now and then an elite or (rarer) a champion - more EP,
 * more health and bite, a Tensura skill or two, a title, a larger body with a shimmer about it, and more to leave when slain - and everywhere a regional look by the land it came from
 * (sand-pale in deserts, frost-pale in the cold, moss-dark in jungles...). Decided once, when it first appears.
 */
public final class Variants {
    public static final TagKey<EntityType<?>> HAS_VARIANTS = TagKey.create(Registries.ENTITY_TYPE, Races.id("has_variants"));
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Races.MOD_ID);
    private static final ResourceLocation MODIFIER = Races.id("variant");
    /** Skills an elite or champion may have learned. */
    private static final List<String> SKILLS = List.of("tensura:self_regeneration", "tensura:strength", "tensura:magic_resistance",
            "tensura:steel_strength", "tensura:physical_attack_resistance", "tensura:pain_resistance", "tensura:magic_sense", "tensura:danger_sense");

    public enum Rank implements StringRepresentable {
        COMMON(1, 1, 1, 0, 1, 1), ELITE(2, 1.5, 3, 1, 1.15, 3), CHAMPION(4, 2, 6, 2, 1.35, 8);
        public static final Codec<Rank> CODEC = StringRepresentable.fromEnum(Rank::values);
        final double health, damage, energy;
        final int skills;
        /** How much larger it stands, and how much more experience it leaves. */
        final double size;
        final int experience;

        Rank(double health, double damage, double energy, int skills, double size, int experience) {
            this.health = health;
            this.damage = damage;
            this.energy = energy;
            this.skills = skills;
            this.size = size;
            this.experience = experience;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** A regional look: a tint over the creature's own colours. */
    public enum Region implements StringRepresentable {
        NONE(0xFFFFFF), SAND(0xF0D9A0), FROST(0xD6ECFF), JUNGLE(0x9CCB78), BOG(0x9AA27A), ASH(0xB08070), DEEP(0x8A94B8), MUSHROOM(0xD8A8C8);
        public static final Codec<Region> CODEC = StringRepresentable.fromEnum(Region::values);
        private final int tint;

        Region(int tint) {
            this.tint = tint;
        }

        public int tint() {
            return tint;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public record Variant(Rank rank, Region region) {
        public static final Variant UNDECIDED = new Variant(Rank.COMMON, Region.NONE);
        static final Codec<Variant> CODEC = RecordCodecBuilder.create(i -> i.group(
                Rank.CODEC.fieldOf("rank").forGetter(Variant::rank),
                Region.CODEC.fieldOf("region").forGetter(Variant::region)
        ).apply(i, Variant::new));
    }

    /** Absent until decided (so a creature loaded from disk keeps what it was). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Variant>> VARIANT = ATTACHMENTS.register("variant",
            () -> AttachmentType.builder(() -> Variant.UNDECIDED).serialize(Variant.CODEC).build());

    private Variants() {
    }

    public static void register(IEventBus modBus, IEventBus gameBus) {
        ATTACHMENTS.register(modBus);
        gameBus.addListener(Variants::onJoin);
        gameBus.addListener(Variants::onStartTracking);
        gameBus.addListener(Variants::onDrops);
        gameBus.addListener(Variants::onExperience);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob) || !mob.getType().is(HAS_VARIANTS)) return;
        if (mob.hasData(VARIANT)) return;
        RandomSource random = mob.getRandom();
        double r = random.nextDouble();
        Rank rank = r < RacesConfig.CHAMPION_CHANCE.get() ? Rank.CHAMPION : r < RacesConfig.CHAMPION_CHANCE.get() + RacesConfig.ELITE_CHANCE.get() ? Rank.ELITE : Rank.COMMON;
        Region region = RacesConfig.REGIONAL_LOOKS.get() ? region(mob.level().getBiome(mob.blockPosition()), mob.blockPosition(), mob.level()) : Region.NONE;
        apply(mob, new Variant(rank, region));
    }

    /** Makes a creature a variant (also for tests and operators). */
    public static void apply(Mob mob, Variant variant) {
        Rank was = mob.hasData(VARIANT) ? mob.getData(VARIANT).rank() : Rank.COMMON;
        mob.setData(VARIANT, variant);
        Rank rank = variant.rank();
        scale(mob, Attributes.MAX_HEALTH, rank.health);
        scale(mob, Attributes.ATTACK_DAMAGE, rank.damage);
        scale(mob, Attributes.SCALE, rank.size);
        mob.setHealth(mob.getMaxHealth());
        if (rank != was) {
            double energy = rank.energy / was.energy;
            AttributeInstance magicule = mob.getAttribute(TensuraAttributes.MAX_MAGICULE), aura = mob.getAttribute(TensuraAttributes.MAX_AURA);
            IExistence existence = TensuraStorages.getExistenceFrom(mob);
            if (magicule != null) {
                magicule.setBaseValue(magicule.getBaseValue() * energy);
                existence.setMagicule(magicule.getValue());
            }
            if (aura != null) {
                aura.setBaseValue(aura.getBaseValue() * energy);
                existence.setAura(aura.getValue());
            }
            existence.markDirty();
            if (rank.skills > was.skills) learn(mob, rank.skills - was.skills + mob.getRandom().nextInt(2));
            // a name someone gave it stays
            if (was != Rank.COMMON || !mob.hasCustomName()) mob.setCustomName(rank == Rank.COMMON ? null : Component.translatable("variant.tensura_anotherworld." + rank.getSerializedName(), mob.getType().getDescription()));
        }
        PacketDistributor.sendToPlayersTrackingEntity(mob, shown(mob, variant));
    }

    private static RacesPayloads.VariantShown shown(Mob mob, Variant v) {
        return new RacesPayloads.VariantShown(mob.getId(), v.region().ordinal(), v.rank().ordinal());
    }

    /** An elite or champion slain by someone leaves more: what {@code loot_table/variant/<rank>.json} gives, on top of its kind's own. */
    private static void onDrops(LivingDropsEvent event) {
        if (!event.isRecentlyHit() || !(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        Rank rank = rank(mob);
        if (rank == Rank.COMMON) return;
        LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                Races.id("variant/" + rank.getSerializedName())));
        LootParams.Builder params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, mob)
                .withParameter(LootContextParams.ORIGIN, mob.position()).withParameter(LootContextParams.DAMAGE_SOURCE, event.getSource())
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, event.getSource().getEntity());
        table.getRandomItems(params.create(LootContextParamSets.ENTITY),
                stack -> event.getDrops().add(new ItemEntity(level, mob.getX(), mob.getY(), mob.getZ(), stack)));
    }

    private static void onExperience(LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof Mob mob) event.setDroppedExperience(event.getDroppedExperience() * rank(mob).experience);
    }

    public static Rank rank(Mob mob) {
        return mob.hasData(VARIANT) ? mob.getData(VARIANT).rank() : Rank.COMMON;
    }

    private static void scale(Mob mob, Holder<Attribute> attribute, double factor) {
        AttributeInstance i = mob.getAttribute(attribute);
        if (i == null) return;
        i.removeModifier(MODIFIER);
        if (factor != 1) i.addPermanentModifier(new AttributeModifier(MODIFIER, factor - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void learn(Mob mob, int n) {
        List<String> pool = new ArrayList<>(SKILLS);
        for (int i = 0; i < n && !pool.isEmpty(); i++) {
            ManasSkill skill = SkillAPI.getSkillRegistry().get(ResourceLocation.parse(pool.remove(mob.getRandom().nextInt(pool.size()))));
            if (skill != null && TensuraBridge.affords(mob, skill)) SkillHelper.learnSkill(mob, new TensuraSkillInstance(skill));
        }
    }

    public static Region region(Holder<Biome> biome, BlockPos pos, Level level) {
        if (level.dimension() == Level.NETHER) return Region.ASH;
        if (biome.is(Biomes.MUSHROOM_FIELDS)) return Region.MUSHROOM;
        if (pos.getY() < 0 || biome.is(Biomes.DEEP_DARK)) return Region.DEEP;
        if (biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BADLANDS)) return Region.SAND;
        if (biome.is(BiomeTags.IS_JUNGLE)) return Region.JUNGLE;
        if (biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) return Region.BOG;
        if (biome.value().coldEnoughToSnow(pos)) return Region.FROST;
        return Region.NONE;
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Mob mob && mob.hasData(VARIANT) && event.getEntity() instanceof ServerPlayer player) {
            Variant v = mob.getData(VARIANT);
            if (v.region() != Region.NONE || v.rank() != Rank.COMMON) PacketDistributor.sendToPlayer(player, shown(mob, v));
        }
    }

    /** For the info command. */
    public static String describe(Mob mob) {
        if (!mob.hasData(VARIANT)) return "undecided";
        Variant v = mob.getData(VARIANT);
        return v.rank().getSerializedName() + " " + v.region().getSerializedName();
    }
}
