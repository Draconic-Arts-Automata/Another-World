package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import com.mojang.serialization.Codec;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.SubordinatesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GiftRules;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Gift a skill (design item 29): a master has a follower learn one of the skills it has mastered itself, and keeps it. The follower must bear a
 * name its master gave, be fed, and be strong enough for the kind of skill. It costs magicules, and for a day the master's own maximum is lower.
 * Unique skills take an ultimate that can give (Shub-Niggurath); ultimates, inborn skills, magic and arts are never given.
 */
public final class Gifts {
    /** The skills a follower was given; the times the gifts a player gave stop weighing on them. */
    public static final Codec<List<String>> GIVEN = Codec.STRING.listOf();
    public static final Codec<List<Long>> WEIGHT = Codec.LONG.listOf();

    /** A skill the master could give this follower: what it costs, and what stands in the way. */
    public record Offer(String skill, Component name, double cost, GiftRules.@Nullable Refusal refusal, double needed) {
    }

    private Gifts() {
    }

    public static int given(LivingEntity sub) {
        return sub.getData(Subordinates.GIFTS).size();
    }

    public static int most(LivingEntity master) {
        return giver(master) ? SubordinatesConfig.GIFTS_WITH_GIVER.get() : SubordinatesConfig.GIFTS.get();
    }

    private static boolean giver(LivingEntity master) {
        return SubordinatesConfig.GIVERS.get().stream().anyMatch(id -> TensuraBridge.holdsLearned(master, id));
    }

    /** Every skill the master could give, the possible ones first; those the follower has already are left out. */
    public static List<Offer> offers(ServerPlayer master, LivingEntity sub) {
        List<Offer> out = new ArrayList<>();
        for (TensuraBridge.Giveable g : TensuraBridge.giveable(master)) {
            Offer offer = offer(master, sub, g);
            if (offer.refusal() != GiftRules.Refusal.HAS_IT) out.add(offer);
        }
        out.sort(Comparator.comparing((Offer o) -> o.refusal() != null).thenComparing(o -> o.name().getString()));
        return out;
    }

    private static Offer offer(ServerPlayer master, LivingEntity sub, TensuraBridge.Giveable g) {
        double cost = GiftRules.cost(g.use(), SubordinatesConfig.GIFT_COST.get(), SubordinatesConfig.GIFT_LEAST.get());
        double needed = SubordinatesConfig.GIFT_EP.get(g.kind()).get();
        List<Long> weighing = GiftRules.weighing(master.getData(Subordinates.GIFT_WEIGHT), master.level().getGameTime());
        return new Offer(g.id(), TensuraBridge.skillName(g.id()), cost, GiftRules.refusal(TensuraBridge.namedBy(sub, master), Appetite.hungry(sub, sub.level().getGameTime()),
                TensuraBridge.holds(sub, g.id()), given(sub), most(master), g.kind(), giver(master), TensuraBridge.ep(sub), needed,
                weighing.size(), SubordinatesConfig.GIFTS_BORNE.get(), master.hasInfiniteMaterials() ? Double.MAX_VALUE : TensuraBridge.magicules(master), cost), needed);
    }

    static SubordinateActions.Result give(ServerPlayer master, LivingEntity sub, String skill) {
        String p = "message.tensura_anotherworld.subordinates.gift.", name = TensuraBridge.name(sub);
        TensuraBridge.Giveable g = TensuraBridge.giveable(master).stream().filter(s -> s.id().equals(skill)).findFirst().orElse(null);
        if (g == null) return SubordinateActions.Result.refused(p + "cannot");
        Offer offer = offer(master, sub, g);
        if (offer.refusal() != null) return refused(offer, name);
        if (!TensuraBridge.learn(sub, skill)) return SubordinateActions.Result.refused(p + "not_learned", name, offer.name().getString());
        TensuraBridge.pay(master, offer.cost());                     // it was there to pay: looked at above
        List<String> given = new ArrayList<>(sub.getData(Subordinates.GIFTS));
        given.add(skill);
        sub.setData(Subordinates.GIFTS, List.copyOf(given));
        long now = master.level().getGameTime();
        List<Long> weight = new ArrayList<>(GiftRules.weighing(master.getData(Subordinates.GIFT_WEIGHT), now));
        weight.add(now + SubordinatesConfig.GIFT_DAYS.get() * 24000L);
        master.setData(Subordinates.GIFT_WEIGHT, List.copyOf(weight));
        weigh(master);
        if (sub.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.END_ROD, sub.getX(), sub.getY() + sub.getBbHeight() / 2, sub.getZ(), 40, 0.4, 0.6, 0.4, 0.05);
            level.playSound(null, sub.blockPosition(), SoundEvents.PLAYER_LEVELUP, sub.getSoundSource(), 0.7F, 1.3F);
        }
        Milestones.award(master, "subordinate/gifted");
        return SubordinateActions.Result.ok(p + "given", name, offer.name().getString());
    }

    private static SubordinateActions.Result refused(Offer offer, String name) {
        return SubordinateActions.Result.refused("message.tensura_anotherworld.subordinates.gift." + offer.refusal().id(), name, offer.name().getString(),
                String.format(Locale.ROOT, "%,.0f", offer.refusal() == GiftRules.Refusal.TOO_WEAK ? offer.needed() : offer.cost()));
    }

    /** The giver's maximum as the gifts weighing on them now leave it. */
    private static void weigh(ServerPlayer player) {
        List<Long> all = player.getData(Subordinates.GIFT_WEIGHT);
        if (!all.isEmpty()) {
            List<Long> still = GiftRules.weighing(all, player.level().getGameTime());
            if (still.size() < all.size()) player.setData(Subordinates.GIFT_WEIGHT, still);
            TensuraBridge.lowerMaximum(player, 1 - GiftRules.left(still.size(), SubordinatesConfig.GIFT_WEIGHT.get()));
        } else {
            TensuraBridge.lowerMaximum(player, 0);
        }
    }

    /** Once a second: a day over lifts its gift's weight (and a player come back from death or a journey has it again). */
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 1) weigh(player);
    }
}
