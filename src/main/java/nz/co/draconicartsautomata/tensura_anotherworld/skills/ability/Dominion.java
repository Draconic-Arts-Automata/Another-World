package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.aspectual.mental.DominateMagic;
import io.github.manasmods.tensura.effect.template.TensuraMobEffect;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.SubordinateHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.core.HoldLedger;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.SubordinatePayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world.SubordinateActions;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Putting others under the user's will, through Tensura's own domination (temporary ownership, mind control). */
public final class Dominion {
    private Dominion() {
    }

    /** Tensura's domination of {@code target} by {@code use}'s user; {@code ticks} -1 = for good. */
    static boolean dominate(Use use, LivingEntity target, int ticks) {
        // Tensura's domination charges the skill's cost itself; the ultimate already has - give back what it takes
        IExistence user = TensuraStorages.getExistenceFrom(use.user());
        double before = user == null ? 0 : user.getMagicule();
        DominateMagic.dominate(use.instance(), use.user(), use.mode(), target, Double.MAX_VALUE, ticks);
        if (user != null && user.getMagicule() < before) {
            user.setMagicule(before);
            user.markDirty();
        }
        IExistence existence = TensuraStorages.getExistenceFrom(target);
        return existence != null && Objects.equals(existence.getTemporaryOwner(), use.user().getUUID());
    }

    private static final String RESERVE = "kingly/";

    static ResourceLocation reserveKey(UUID target) {
        return Skills.id(RESERVE + target);
    }

    /**
     * Michael's Kingly Domination: places any life-form under the user's will - if the user's available energy
     * (current magicules) is greater than the target's. The target's whole energy (max EP) is then held out of the
     * user's max magicules to keep the control, until the target dies or is let go.
     */
    public static Ability kinglyDomination(double magicules, int cooldown, double range) {
        return new Strikes.Simple("kingly_domination", magicules, cooldown, use -> {
            LivingEntity target = use.target(range);
            if (target == null || Strikes.untouchable(target)) {
                use.fail("tensura_anotherworld.ability.no_target");
                return false;
            }
            IExistence mine = TensuraStorages.getExistenceFrom(use.user());
            double theirs = EnergyHelper.getMaxEP(target);
            if (mine == null || mine.getMagicule() <= theirs) {
                use.fail("tensura_anotherworld.domination.too_strong", target.getDisplayName());
                return true;
            }
            if (!dominate(use, target, -1)) return false;
            Holds holds = Holds.of(use.level().getServer());
            holds.ledger.hold(target.getUUID(), use.user().getUUID());
            holds.setDirty();
            reserve(use.user(), target.getUUID(), theirs);
            use.tell("tensura_anotherworld.domination.done", target.getDisplayName());
            use.cast();
            return true;
        });
    }

    /** Holds {@code energy} out of the holder's max magicules for a creature. */
    private static void reserve(LivingEntity holder, UUID target, double energy) {
        AttributeInstance max = holder.getAttribute(TensuraAttributes.MAX_MAGICULE);
        if (max != null) max.addOrReplacePermanentModifier(new AttributeModifier(reserveKey(target), -energy, AttributeModifier.Operation.ADD_VALUE));
    }

    /** A holder who died and came back has a new body, without what the old one held out: the hold still costs it. */
    private static void keepReserved(LivingEntity holder, LivingEntity target) {
        AttributeInstance max = holder.getAttribute(TensuraAttributes.MAX_MAGICULE);
        if (max != null && !max.hasModifier(reserveKey(target.getUUID()))) reserve(holder, target.getUUID(), EnergyHelper.getMaxEP(target));
    }

    /** Who holds whom under Kingly Domination, kept with the world: a hold can end while its holder is away. */
    private static final class Holds extends SavedData {
        final HoldLedger ledger = new HoldLedger();

        static Holds of(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Holds::new, Holds::load, null), "skills_kingly_holds");
        }

        static Holds load(CompoundTag tag, HolderLookup.Provider registries) {
            Holds out = new Holds();
            for (String target : tag.getAllKeys()) out.ledger.hold(UUID.fromString(target), tag.getUUID(target));
            return out;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ledger.all().forEach((target, holder) -> tag.putUUID(target.toString(), holder));
            return tag;
        }
    }

    @Nullable
    private static LivingEntity find(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) if (level.getEntity(id) instanceof LivingEntity living) return living;
        return null;
    }

    /** Ends the hold on a creature; its energy goes back to its holder now, or when the holder is next about. */
    private static void free(MinecraftServer server, UUID target) {
        Holds holds = Holds.of(server);
        UUID holder = holds.ledger.free(target);
        if (holder == null) return;
        holds.setDirty();
        LivingEntity about = find(server, holder);
        if (about != null) settle(holds, about);
    }

    /** Gives a holder back what is still reserved for creatures it doesn't hold any more. */
    private static void settle(Holds holds, LivingEntity holder) {
        AttributeInstance max = holder.getAttribute(TensuraAttributes.MAX_MAGICULE);
        if (max == null) return;
        for (AttributeModifier m : List.copyOf(max.getModifiers())) {
            if (!m.id().getNamespace().equals(Skills.MOD_ID) || !m.id().getPath().startsWith(RESERVE)) continue;
            if (!held(holds, holder.getUUID(), m.id().getPath().substring(RESERVE.length()))) max.removeModifier(m.id());
        }
    }

    private static boolean held(Holds holds, UUID holder, String target) {
        try {
            return holds.ledger.holds(holder, UUID.fromString(target));
        } catch (IllegalArgumentException old) {
            return false;                                              // reserved before holds were kept: nothing would ever end it
        }
    }

    /** A held creature dies: its energy comes back to whoever held it. */
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level) free(level.getServer(), event.getEntity().getUUID());
    }

    /** A held creature is removed for good (unloading and changing worlds don't count, nor does a player leaving). */
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof LivingEntity gone) || gone instanceof Player) return;
        Entity.RemovalReason why = gone.getRemovalReason();
        if (why != null && why.shouldDestroy()) free(level.getServer(), gone.getUUID());
    }

    /** A holder is back: what ended while it was away is settled. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof LivingEntity back) settle(Holds.of(level.getServer()), back);
    }

    /** Once a second: a held creature that is no longer under its holder's will (let go, taken by another) is free; the others cost their holder. */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        for (Map.Entry<UUID, UUID> hold : Holds.of(server).ledger.all().entrySet()) {
            LivingEntity target = find(server, hold.getKey());
            if (target == null) continue;                              // unloaded, or a player who left: still held
            IExistence existence = TensuraStorages.getExistenceFrom(target);
            if (existence != null && !hold.getValue().equals(existence.getTemporaryOwner())) {
                free(server, hold.getKey());
            } else if (find(server, hold.getValue()) instanceof LivingEntity holder && holder.isAlive()) {
                keepReserved(holder, target);
            }
        }
    }

    /**
     * Belphegor's essence: absolute domination over those with wisdom and emotions - any target without an ultimate
     * skill falls under the user's will for {@code seconds} (Tensura's mind control).
     */
    public static Ability absoluteDomination(double magicules, int cooldown, double range, int seconds) {
        return new Strikes.Simple("absolute_domination", magicules, cooldown, use -> {
            LivingEntity target = use.target(range);
            if (target == null || Strikes.untouchable(target)) {
                use.fail("tensura_anotherworld.ability.no_target");
                return false;
            }
            if (Strikes.hasUltimate(target)) {
                use.fail("tensura_anotherworld.domination.resisted", target.getDisplayName());
                return true;
            }
            if (!dominate(use, target, seconds * 20)) return false;
            use.tell("tensura_anotherworld.domination.done", target.getDisplayName());
            use.cast();
            return true;
        });
    }

    /**
     * Melchizedek: instantly analyses the target's power (its EP, told to the user) and puts it under control for
     * {@code seconds} if the user's power is the greater.
     */
    public static Ability analyseAndControl(double magicules, int cooldown, double range, int seconds) {
        return new Strikes.Simple("analyse_control", magicules, cooldown, use -> {
            LivingEntity target = use.target(range);
            if (target == null || Strikes.untouchable(target)) {
                use.fail("tensura_anotherworld.ability.no_target");
                return false;
            }
            double theirs = EnergyHelper.getMaxEP(target), mine = EnergyHelper.getMaxEP(use.user());
            if (use.user() instanceof Player player) {
                player.displayClientMessage(Component.translatable("tensura_anotherworld.analysis.power", target.getDisplayName(), Math.round(theirs), Math.round(mine)), false);
            }
            if (theirs >= mine) {
                use.fail("tensura_anotherworld.domination.too_strong", target.getDisplayName());
                return true;
            }
            if (dominate(use, target, seconds * 20)) use.tell("tensura_anotherworld.domination.done", target.getDisplayName());
            use.cast();
            return true;
        });
    }

    /**
     * Michael's Castle Guard: an impenetrable barrier around the user, held up by the loyalty of their subjects -
     * inside {@code radius}, nobody else can use skills or magic (Tensura's anti-skill and anti-magic), and nothing
     * made of skills, magic or the elements reaches the user. Every loyal subordinate nearby carries a tenth of the
     * cost (up to nine tenths).
     */
    public static Passive castleGuard(double radius, double upkeep) {
        return new Passive() {
            @Override
            public double upkeep() {
                return 0;                                           // paid in second(), by loyalty
            }

            @Override
            public void second(LivingEntity owner, ManasSkillInstance instance) {
                int loyal = 0;
                for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(radius))) {
                    if (e == owner) continue;
                    if (SubordinateHelper.isSubordinate(owner, e)) {
                        loyal++;
                        continue;
                    }
                    for (var effect : java.util.List.of(TensuraMobEffects.ANTI_SKILL, TensuraMobEffects.ANTI_MAGIC)) {
                        TensuraMobEffect.addEffect(e, new MobEffectInstance(TensuraMobEffects.getReference(effect), 50, 0, false, true, true), owner, instance.getSkill());
                    }
                }
                double cost = upkeep * Math.max(0.1, 1 - 0.1 * loyal);
                if (EnergyHelper.isOutOfEnergy(owner, 0.0, cost)) {
                    instance.setToggled(false);
                    instance.getSkill().onToggleOff(instance, owner);
                    instance.markDirty();
                }
            }

            @Override
            public boolean blocks(LivingEntity owner, ManasSkillInstance instance, DamageSource source, float amount) {
                var t = (io.github.manasmods.tensura.damage.TensuraDamageSource) (Object) source;
                return t.tensura$getAbilityInstance() != null || t.tensura$getMagicType() != null || t.tensura$getElement() != null;
            }
        };
    }

    /** Shub-Niggurath's Skill Gift: opens the page of the follower looked at within {@code range}, to give it a skill there. */
    public static Ability skillGift(double range) {
        return new Strikes.Simple("skill_gift", 0, 20, use -> {
            LivingEntity target = use.target(range);
            if (target == null || !(use.user() instanceof ServerPlayer player) || !SubordinateActions.mine(player, target)) {
                use.fail("tensura_anotherworld.ability.no_ally");
                return false;
            }
            SubordinatePayloads.open(player, target);
            return false;                                           // the gift itself is paid for on the page
        });
    }
}
