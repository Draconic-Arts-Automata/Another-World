package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import com.mojang.serialization.Codec;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic.SpiritLevel;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.spirit.ISpiritWielder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.RacesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.races.core.ContractTerms;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Elements;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.LineRace;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Contracts with elemental lords. A lord worn down by someone a greater spirit of its element dwells in (or a greater
 * elemental of that element) offers itself instead of falling; given its element's core it goes to dwell in them: their
 * spirit of that element is a lord's (Tensura's fourth level), their magicules grow, and a boon of the element stays
 * with them. Kept through death.
 */
public final class Contracts {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Races.MOD_ID);
    private static final Supplier<AttachmentType<List<Affinity>>> HELD = ATTACHMENTS.register("lord_contracts",
            () -> AttachmentType.<List<Affinity>>builder(() -> List.of()).serialize(Codec.list(Affinity.CODEC)).copyOnDeath().build());
    private static final ResourceLocation MODIFIER = Races.id("lord_contracts");

    private Contracts() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    public static List<Affinity> of(ServerPlayer player) {
        return player.getData(HELD);
    }

    /** Whether the lord of {@code element} would offer this player a contract. */
    public static boolean worthy(ServerPlayer player, Affinity element) {
        ISpiritWielder spirits = TensuraStorages.getSpiritFrom(player);
        Optional<ManasRaceInstance> race = RaceAPI.getRaceFrom(player).getRace();
        int stage = race.isPresent() && race.get().getRace() instanceof LineRace line && Elements.of(race.get()).filter(a -> a == element).isPresent()
                ? line.spec().elementStage() : 0;
        return ContractTerms.worthy(of(player).size(), RacesConfig.MAX_CONTRACTS.get(), of(player).contains(element),
                spirits == null ? 0 : spirits.getSpiritLevelId(tensura(element)), stage);
    }

    /** The lord of {@code element} binds itself to the player. */
    public static void form(ServerPlayer player, Affinity element) {
        if (of(player).contains(element)) return;
        List<Affinity> held = new ArrayList<>(of(player));
        held.add(element);
        player.setData(HELD, List.copyOf(held));
        second(player);
        player.sendSystemMessage(Component.translatable("message.tensura_anotherworld.contract.formed", name(element)).withStyle(ChatFormatting.GOLD));
        Milestones.award(player, "spirit/contract");
    }

    /** Ends a contract: the lord's boon and strength go with it, a greater spirit stays. False if there was none. */
    public static boolean release(ServerPlayer player, Affinity element) {
        List<Affinity> held = new ArrayList<>(of(player));
        if (!held.remove(element)) return false;
        player.setData(HELD, List.copyOf(held));
        ISpiritWielder spirits = TensuraStorages.getSpiritFrom(player);
        if (spirits != null && spirits.getSpiritLevelId(tensura(element)) >= SpiritLevel.LORD.getId()) {
            spirits.setSpiritLevel(tensura(element), SpiritLevel.GREATER);
            spirits.markDirty();
        }
        strength(player, held.size());
        return true;
    }

    /** Each second: what the contracts give is there (also after a death, or a rebirth that cleared the spirits). */
    public static void second(ServerPlayer player) {
        List<Affinity> held = of(player);
        strength(player, held.size());
        if (held.isEmpty()) return;
        ISpiritWielder spirits = TensuraStorages.getSpiritFrom(player);
        for (Affinity a : held) {
            boon(player, a);
            if (spirits != null && spirits.getSpiritLevelId(tensura(a)) < SpiritLevel.LORD.getId() && spirits.setSpiritLevel(tensura(a), SpiritLevel.LORD))
                spirits.markDirty();
        }
    }

    private static void strength(ServerPlayer player, int contracts) {
        AttributeInstance magicule = player.getAttribute(TensuraAttributes.MAX_MAGICULE);
        if (magicule == null) return;
        double share = contracts * RacesConfig.CONTRACT_MAGICULE.get();
        AttributeModifier was = magicule.getModifier(MODIFIER);
        if (was == null ? share == 0 : was.amount() == share) return;
        magicule.removeModifier(MODIFIER);
        if (share > 0) magicule.addTransientModifier(new AttributeModifier(MODIFIER, share, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    /** What a lord's presence does for the one it dwells in. */
    private static void boon(ServerPlayer player, Affinity element) {
        switch (element) {
            case FLAME -> keep(player, MobEffects.FIRE_RESISTANCE, 0);
            case WATER -> {
                keep(player, MobEffects.WATER_BREATHING, 0);
                if (player.isInWater()) keep(player, MobEffects.DOLPHINS_GRACE, 0);
            }
            case WIND -> keep(player, MobEffects.MOVEMENT_SPEED, 0);
            case EARTH -> keep(player, MobEffects.DIG_SPEED, 1);
            case SPACE -> {
                if (player.fallDistance > 3 && !player.isShiftKeyDown()) keep(player, MobEffects.SLOW_FALLING, 0);
            }
            case LIGHT -> {
                keep(player, MobEffects.NIGHT_VISION, 0);
                player.removeEffect(MobEffects.BLINDNESS);
            }
            case DARKNESS -> {
                player.removeEffect(MobEffects.DARKNESS);
                if (player.level().getMaxLocalRawBrightness(player.blockPosition()) < 8) keep(player, MobEffects.DAMAGE_BOOST, 0);
            }
        }
    }

    /** Keeps an effect up without a break (night vision flickers under ten seconds). */
    private static void keep(ServerPlayer player, Holder<MobEffect> effect, int level) {
        int ticks = effect == MobEffects.NIGHT_VISION ? 300 : 60;
        player.addEffect(new MobEffectInstance(effect, ticks, level, true, false, true));
    }

    public static Component name(Affinity element) {
        return Component.translatable("element.tensura_anotherworld." + element.getSerializedName());
    }

    /** The element as Tensura names it. */
    static Element tensura(Affinity element) {
        return Element.valueOf(element.name());
    }
}
