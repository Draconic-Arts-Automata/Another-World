package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import com.mojang.serialization.Codec;
import java.util.List;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.LairShape;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

/** The True Dragons: what each is of, where it sleeps, what it longs for, and the scale it gives those it favours. */
public enum DragonKind implements StringRepresentable {
    STORM("storm", Level.OVERWORLD, "tensura:element_core_wind", DamageTypeTags.IS_LIGHTNING, ParticleTypes.ELECTRIC_SPARK, SoundEvents.LIGHTNING_BOLT_THUNDER, BossEvent.BossBarColor.BLUE,
            new Want("channeling_trident", "minecraft:trident", 1), new Want("wind_cores", "tensura:element_core_wind", 4)),
    FROST("frost", Level.OVERWORLD, "tensura:element_core_water", DamageTypeTags.IS_FREEZING, ParticleTypes.SNOWFLAKE, SoundEvents.GLASS_BREAK, BossEvent.BossBarColor.WHITE,
            new Want("heart_of_the_sea", "minecraft:heart_of_the_sea", 1), new Want("water_cores", "tensura:element_core_water", 4)),
    FLAME("flame", Level.NETHER, "tensura:element_core_fire", DamageTypeTags.IS_FIRE, ParticleTypes.FLAME, SoundEvents.BLAZE_SHOOT, BossEvent.BossBarColor.RED,
            new Want("netherite_ingots", "minecraft:netherite_ingot", 2), new Want("fire_cores", "tensura:element_core_fire", 4)),
    STAR("star", Level.END, "tensura:element_core_space", DamageTypeTags.IS_FALL, ParticleTypes.END_ROD, SoundEvents.AMETHYST_BLOCK_RESONATE, BossEvent.BossBarColor.PURPLE,
            new Want("nether_star", "minecraft:nether_star", 1), new Want("space_cores", "tensura:element_core_space", 4));

    public static final Codec<DragonKind> CODEC = StringRepresentable.fromEnum(DragonKind::values);

    /** One thing it longs for: {@code count} of an item (named by {@code id} in the lang file); a trident must call lightning. */
    public record Want(String id, String item, int count) {
        public boolean is(ItemStack stack) {
            if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.parse(item))) return false;
            return !stack.is(Items.TRIDENT) || stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).keySet().stream()
                    .anyMatch(e -> e.is(Enchantments.CHANNELING));
        }

        /** Whether a player holding {@code held} has all of it: not all that it longs for stacks (element cores don't), so all they carry counts. */
        public boolean brought(Player player, ItemStack held) {
            return is(held) && (player.hasInfiniteMaterials() || player.getInventory().countItem(held.getItem()) >= count);
        }

        /** Takes it: first from the hand, then from whatever else they carry. */
        public void take(Player player, ItemStack held) {
            if (player.hasInfiniteMaterials()) return;
            int left = count - Math.min(count, held.getCount());
            held.shrink(count);
            for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack == held || !is(stack)) continue;
                int part = Math.min(left, stack.getCount());
                stack.shrink(part);
                left -= part;
            }
        }

        public Component text() {
            return Component.translatable("message.tensura_anotherworld.dragon.want." + id);
        }
    }

    private final String id;
    private final ResourceKey<Level> home;
    private final String core;
    private final TagKey<DamageType> element;
    private final ParticleOptions mote;
    private final SoundEvent voice;
    private final BossEvent.BossBarColor bar;
    private final List<Want> wants;

    DragonKind(String id, ResourceKey<Level> home, String core, TagKey<DamageType> element, ParticleOptions mote, SoundEvent voice, BossEvent.BossBarColor bar, Want... wants) {
        this.id = id;
        this.home = home;
        this.core = core;
        this.element = element;
        this.mote = mote;
        this.voice = voice;
        this.bar = bar;
        this.wants = List.of(wants);
    }

    /** The world its lair is in. */
    public ResourceKey<Level> home() {
        return home;
    }

    /** The element core it leaves when it is beaten. */
    public String core() {
        return core;
    }

    /** What harms neither it nor those it favours. */
    public TagKey<DamageType> element() {
        return element;
    }

    /** What it is seen and heard by. */
    public ParticleOptions mote() {
        return mote;
    }

    public SoundEvent voice() {
        return voice;
    }

    public BossEvent.BossBarColor bar() {
        return bar;
    }

    /** What its lair is built of. */
    public LairShape.Look lair() {
        return LairShape.Look.valueOf(name());
    }

    public List<Want> wants() {
        return wants;
    }

    /** What its friends call it by. */
    public ItemStack scale() {
        return new ItemStack(RacesItems.SCALES.get(this).get());
    }

    public Component title() {
        return Component.translatable("entity.tensura_anotherworld." + id + "_dragon");
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
