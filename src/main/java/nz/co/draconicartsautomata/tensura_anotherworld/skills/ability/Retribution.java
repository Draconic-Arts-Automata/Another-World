package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import com.mojang.serialization.Codec;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Jibril's Retribution: the target's body reproduces all the damage it has ever inflicted on opponents it defeated.
 * The record: damage each creature deals is kept per victim while the victim lives; when the victim dies, what its
 * killers dealt it goes onto their ledger (an attachment that lasts).
 */
public final class Retribution {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Skills.MOD_ID);
    /** Damage this creature has dealt to opponents it defeated. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> LEDGER = ATTACHMENTS.register("defeated_damage",
            () -> AttachmentType.builder(() -> 0F).serialize(Codec.FLOAT).copyOnDeath().build());
    /** Victim -> attacker -> damage, while the victim lives (not saved: an unfinished fight starts over). */
    private static final Map<LivingEntity, Map<UUID, Float>> OPEN = new WeakHashMap<>();

    private Retribution() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    public static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == victim) return;
        OPEN.computeIfAbsent(victim, v -> new HashMap<>()).merge(attacker.getUUID(), event.getNewDamage(), Float::sum);
    }

    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        Map<UUID, Float> dealt = OPEN.remove(victim);
        if (dealt == null || !(event.getSource().getEntity() instanceof LivingEntity killer)) return;
        Float share = dealt.get(killer.getUUID());
        if (share != null) killer.setData(LEDGER, killer.getData(LEDGER) + share);
    }

    /**
     * The retribution, on the creature looked at within {@code range}. Only a higher authority resists: a target with
     * an ultimate skill of its own and more power (EP) than the user.
     */
    public static Ability retribution(double magicules, int cooldown, double range) {
        return new Strikes.Simple("retribution", magicules, cooldown, use -> {
            LivingEntity target = use.target(range);
            if (target == null || Strikes.untouchable(target)) {
                use.fail("tensura_anotherworld.ability.no_target");
                return false;
            }
            if (Strikes.hasUltimate(target) && EnergyHelper.getMaxEP(target) > EnergyHelper.getMaxEP(use.user())) {
                use.fail("tensura_anotherworld.retribution.resisted", target.getDisplayName());
                return true;
            }
            float owed = target.getData(LEDGER);
            if (owed <= 0) {
                use.fail("tensura_anotherworld.retribution.innocent", target.getDisplayName());
                return true;
            }
            target.hurt(use.source(TensuraDamageTypes.REFLECTED), owed);
            use.level().sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + 1, target.getZ(), 30, 0.4, 0.8, 0.4, 0.2);
            use.cast();
            return true;
        });
    }
}
