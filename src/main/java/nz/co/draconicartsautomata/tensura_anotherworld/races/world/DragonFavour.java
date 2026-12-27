package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.TrueDragon;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The favour of a True Dragon: earned by bringing it all it longs for while it is at peace, lost by striking it. It
 * blesses those it favours, and answers its scale once a week: an image of it fights beside them for a while.
 */
public final class DragonFavour {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Races.MOD_ID);

    /** How a player stands with one: which of its wants were met (a bit each), and when it may be called again (game time). */
    record Standing(int given, long callAt) {
        static final Standing NONE = new Standing(0, 0);
        static final Codec<Standing> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("given").forGetter(Standing::given),
                Codec.LONG.fieldOf("call_at").forGetter(Standing::callAt)).apply(i, Standing::new));
    }

    private static final Supplier<AttachmentType<Map<DragonKind, Standing>>> STANDINGS = ATTACHMENTS.register("dragon_favour",
            () -> AttachmentType.<Map<DragonKind, Standing>>builder(() -> Map.of()).serialize(Codec.unboundedMap(DragonKind.CODEC, Standing.CODEC)).copyOnDeath().build());

    private DragonFavour() {
    }

    public static void register(IEventBus modBus, IEventBus bus) {
        ATTACHMENTS.register(modBus);
        bus.addListener((LivingIncomingDamageEvent event) -> {
            if (!(event.getEntity() instanceof ServerPlayer p)) return;
            for (DragonKind kind : DragonKind.values()) if (event.getSource().is(kind.element()) && favoured(p, kind)) event.setCanceled(true);
        });
    }

    private static Standing of(ServerPlayer player, DragonKind kind) {
        return player.getData(STANDINGS).getOrDefault(kind, Standing.NONE);
    }

    private static void set(ServerPlayer player, DragonKind kind, Standing now) {
        Map<DragonKind, Standing> all = new HashMap<>(player.getData(STANDINGS));
        all.put(kind, now);
        player.setData(STANDINGS, Map.copyOf(all));
    }

    public static boolean favoured(ServerPlayer player, DragonKind kind) {
        return of(player, kind).given() == (1 << kind.wants().size()) - 1;
    }

    /** What is held out to it: taken if it still longs for it. False if it is nothing to it. */
    public static boolean give(ServerPlayer player, DragonKind kind, ItemStack held) {
        Standing was = of(player, kind);
        for (int i = 0; i < kind.wants().size(); i++) {
            DragonKind.Want want = kind.wants().get(i);
            if ((was.given() & 1 << i) != 0 || !want.brought(player, held)) continue;
            want.take(player, held);
            set(player, kind, new Standing(was.given() | 1 << i, was.callAt()));
            if (!favoured(player, kind)) {
                tell(player, "took", kind.title(), missing(player, kind));
                return true;
            }
            tell(player, "favour." + kind.getSerializedName(), kind.title());
            player.getInventory().placeItemBackInInventory(kind.scale());
            Milestones.award(player, "dragon/" + kind.getSerializedName() + "_favour");
            return true;
        }
        return false;
    }

    /** Spoken to with nothing it wants: it says what it longs for, or gives a friend its scale again. */
    public static void speak(ServerPlayer player, DragonKind kind) {
        if (!favoured(player, kind)) {
            tell(player, "longs." + kind.getSerializedName(), kind.title(), missing(player, kind));
        } else if (player.getInventory().contains(s -> s.is(kind.scale().getItem()))) {
            tell(player, "friend", kind.title());
            DragonLairs.tell(player);
        } else {
            tell(player, "scale", kind.title());
            player.getInventory().placeItemBackInInventory(kind.scale());
        }
    }

    private static Component missing(ServerPlayer player, DragonKind kind) {
        Component out = Component.empty();
        boolean first = true;
        for (int i = 0; i < kind.wants().size(); i++) {
            if ((of(player, kind).given() & 1 << i) != 0) continue;
            Component one = kind.wants().get(i).text();
            out = first ? one : Component.translatable("message.tensura_anotherworld.dragon.and", out, one);
            first = false;
        }
        return out;
    }

    /** A friend struck it: its favour is gone, and it must all be given again. */
    public static void lose(ServerPlayer player, DragonKind kind) {
        if (!favoured(player, kind)) return;
        set(player, kind, new Standing(0, of(player, kind).callAt()));
        tell(player, "lost", kind.title());
    }

    /** A friend calls it by its scale; false if it doesn't come. */
    public static boolean call(ServerPlayer player, DragonKind kind) {
        if (!favoured(player, kind)) {
            tell(player, "deaf", kind.title());
            return false;
        }
        ServerLevel level = player.serverLevel();
        long left = of(player, kind).callAt() - level.getGameTime();
        if (left > 0) {
            tell(player, "rests", kind.title(), Component.literal(String.format(Locale.ROOT, "%.1f", left / 24000.0)));
            return false;
        }
        TrueDragon dragon = RacesEntities.DRAGONS.get(kind).get().create(level);
        if (dragon == null) return false;
        dragon.moveTo(player.getX() - 14, player.getY() + TrueDragon.ALOFT, player.getZ(), -90, 0);
        dragon.answer(player);
        level.addFreshEntity(dragon);
        set(player, kind, new Standing(of(player, kind).given(), level.getGameTime() + RacesConfig.DRAGON_CALL_DAYS.get() * 24000L));
        level.playSound(null, player.blockPosition(), kind.voice(), SoundSource.PLAYERS, 6, 0.7F);
        tell(player, "comes", kind.title());
        return true;
    }

    /** Each second: a dragon's friends have its blessing, and another where its element is. */
    public static void second(ServerPlayer player) {
        for (DragonKind kind : DragonKind.values()) {
            if (!favoured(player, kind)) continue;
            bless(player, switch (kind) {
                case STORM -> MobEffects.MOVEMENT_SPEED;
                case FROST -> MobEffects.DAMAGE_RESISTANCE;
                case FLAME -> MobEffects.FIRE_RESISTANCE;
                case STAR -> MobEffects.LUCK;
            });
            if (kind == DragonKind.FROST) player.setTicksFrozen(0);
            if (inElement(player, kind)) bless(player, switch (kind) {
                case STORM, FLAME -> MobEffects.DAMAGE_BOOST;
                case FROST -> MobEffects.REGENERATION;
                case STAR -> MobEffects.DIG_SPEED;
            });
        }
    }

    /** Longer than a second, so it doesn't end between two; one that heals is only given anew when it has run out, as each time begins its count again. */
    private static void bless(ServerPlayer player, Holder<MobEffect> effect) {
        if (effect != MobEffects.REGENERATION || !player.hasEffect(effect)) player.addEffect(new MobEffectInstance(effect, 60, 0, true, false, true));
    }

    /** Rain for the storm, a cold place for frost, a world of heat for flame, open stars for the star. */
    private static boolean inElement(ServerPlayer player, DragonKind kind) {
        ServerLevel level = player.serverLevel();
        BlockPos head = player.blockPosition().above();
        return switch (kind) {
            case STORM -> level.isRainingAt(head) || DragonSky.under(player);
            case FROST -> level.getBiome(head).value().coldEnoughToSnow(head);
            case FLAME -> level.dimensionType().ultraWarm();
            case STAR -> level.dimension() == Level.END || level.isNight() && level.canSeeSky(head);
        };
    }

    private static void tell(ServerPlayer player, String what, Component... args) {
        player.sendSystemMessage(Component.translatable("message.tensura_anotherworld.dragon." + what, (Object[]) args).withStyle(ChatFormatting.AQUA));
    }
}
