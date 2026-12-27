package nz.co.draconicartsautomata.tensura_anotherworld.nation;

import nz.co.draconicartsautomata.nations.api.RevivalHooks;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.TensuraAnotherWorld;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.tensura.TensuraBridge;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;

/**
 * Bringing a nation's dead back in Tensura's terms: one whose soul was taken or who was devoured is gone for good
 * ({@link #SOUL_LOST}); the leader gives magicules of their own; and who comes back is no second helping of EP for a killer.
 */
final class Homecoming implements RevivalHooks {
    /** Deaths nobody comes back from. */
    static final TagKey<DamageType> SOUL_LOST = TagKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, "soul_lost"));

    @Override
    public boolean lost(NationRecord settlement, LivingEntity dead, DamageSource source) {
        return source.is(SOUL_LOST);
    }

    private static long magicules(double factor) {
        return Math.round(NationExtrasConfig.REVIVAL_MAGICULES.get() * factor);
    }

    @Override
    public Optional<Component> price(NationRecord settlement, double factor) {
        long price = magicules(factor);
        return price == 0 ? Optional.empty() : Optional.of(Component.translatable("screen.tensura_anotherworld.nation.revival.magicules", String.format("%,d", price))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public Optional<String> pay(NationRecord settlement, ServerPlayer leader, double factor) {
        return leader.isCreative() || TensuraBridge.spend(leader, magicules(factor)) ? Optional.empty() : Optional.of("message.tensura_anotherworld.nation.revival.magicules");
    }

    @Override
    public void returned(NationRecord settlement, LivingEntity who) {
        TensuraBridge.restored(who);
    }
}
