package nz.co.draconicartsautomata.tensura_anotherworld.nation;

import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.nations.api.MembershipEvent;
import nz.co.draconicartsautomata.nations.api.MembershipHooks;
import nz.co.draconicartsautomata.nations.core.Diplomacy;
import nz.co.draconicartsautomata.nations.core.Membership;
import nz.co.draconicartsautomata.nations.core.RivalRace;
import nz.co.draconicartsautomata.nations.network.MembershipPayloads;
import nz.co.draconicartsautomata.nations.registry.ModRegistries;
import nz.co.draconicartsautomata.nations.world.Joinable;
import nz.co.draconicartsautomata.nations.world.Member;
import nz.co.draconicartsautomata.nations.world.Memberships;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.RivalDiplomacy;
import nz.co.draconicartsautomata.nations.world.RivalRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.core.Dues;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Joining a rival nation ({@code docs/design/08-nation-people.md}, "Joining another nation"): the framework's membership
 * ({@link Memberships}) in SlimePack's terms. Its core opens the membership screen. A people asks for strength or for a gift of
 * what it wants before it lets anyone in; members bring it such goods for contribution, rise by contribution and EP, and take
 * a daily share of what it trades.
 */
public final class Allegiance implements MembershipHooks {
    private static final String STRENGTH = "tensura_anotherworld:strength", GIFT = "tensura_anotherworld:gift";
    private static final String GIVE = "tensura_anotherworld_give", SHARE = "tensura_anotherworld_share", STATE = "tensura_anotherworld_allegiance";
    /** How near the seat a member must be to give and take. */
    private static final double REACH = 48;

    static void listen(IEventBus game) {
        game.addListener(Allegiance::onUse);
        game.addListener((MembershipEvent event) -> {
            if (event.settlement() instanceof RivalRecord && event.change() == MembershipEvent.Change.ENTERED) {
                event.player().ifPresent(p -> Milestones.award(p, "nation/joined"));
            }
        });
    }

    /** A rival's core used: its membership screen (the block itself only knows the players' nations). */
    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player) || player.isSecondaryUseActive()
                || !event.getLevel().getBlockState(event.getPos()).is(ModRegistries.CORE.get())) return;
        NationData.get(player.server).rivals().stream()
                .filter(r -> r.dimension.equals(player.level().dimension()) && r.seat.equals(event.getPos())).findFirst().ifPresent(r -> {
                    MembershipPayloads.open(player, r);
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.SUCCESS);
                });
    }

    @Override
    public int realm(ServerPlayer player) {
        return Dues.thousands(EnergyHelper.getMaxEP(player));
    }

    @Override
    public Component realmName(int realm) {
        return realm == 0 ? Component.translatable("screen.tensura_anotherworld.allegiance.any_ep")
                : Component.translatable("screen.tensura_anotherworld.allegiance.ep", String.format("%,d", realm * 1000));
    }

    // ---- getting in ------------------------------------------------------------------------------------------------

    @Override
    public Optional<Component> enter(ServerPlayer player, Joinable s, Membership m, Member candidate) {
        if (!(s instanceof RivalRecord r)) return Optional.empty();
        if (tooFar(player, r)) return Optional.of(far(r));
        if (atWar(player, r)) return Optional.of(Component.translatable("message.tensura_anotherworld.allegiance.war", r.name));
        return switch (m.entrance()) {
            case STRENGTH -> EnergyHelper.getMaxEP(player) >= NationExtrasConfig.JOIN_EP.get() ? Optional.empty() : Optional.of(strength(player));
            case GIFT -> give(player, r).isPresent() ? Optional.empty() : Optional.of(wants(r));
            default -> Optional.empty();
        };
    }

    @Override
    public List<Component> trial(ServerPlayer player, Joinable s, Membership m, Member candidate) {
        if (!(s instanceof RivalRecord r)) return List.of();
        return switch (m.entrance()) {
            case STRENGTH -> List.of(strength(player));
            case GIFT -> List.of(wants(r));
            default -> List.of();
        };
    }

    private static Component strength(ServerPlayer player) {
        return Component.translatable("screen.tensura_anotherworld.allegiance.strength", String.format("%,d", NationExtrasConfig.JOIN_EP.get()),
                String.format("%,d", Math.round(EnergyHelper.getMaxEP(player))));
    }

    private static boolean atWar(ServerPlayer player, RivalRecord r) {
        RivalRecord.Relation relation = r.relations.get(player.getUUID());
        return relation != null && relation.stance == Diplomacy.Stance.WAR;
    }

    // ---- a member's day --------------------------------------------------------------------------------------------

    @Override
    public List<String> actions(ServerPlayer player, Joinable s, Membership m, Optional<Member> member) {
        return s instanceof RivalRecord && member.isPresent() && !member.get().candidate() ? List.of(GIVE, SHARE) : List.of();
    }

    @Override
    public Optional<Component> refusal(ServerPlayer player, Joinable s, Membership m, Optional<Member> member, String action) {
        if (!(s instanceof RivalRecord r) || member.isEmpty()) return Optional.empty();
        if (tooFar(player, r)) return Optional.of(far(r));
        Dues.Day today = today(player);
        if (action.equals(GIVE)) {
            if (today.gave() >= NationExtrasConfig.JOIN_GIFTS.get()) return Optional.of(Component.translatable("message.tensura_anotherworld.allegiance.gave", r.name));
            return carried(player, r).isPresent() ? Optional.empty() : Optional.of(wants(r));
        }
        if (Dues.share(member.get().rank(), 1) == 0) {
            return Optional.of(Component.translatable("message.tensura_anotherworld.allegiance.newcomer", Memberships.rankName(m, 1)));
        }
        return today.shared() ? Optional.of(Component.translatable("message.tensura_anotherworld.allegiance.shared")) : Optional.empty();
    }

    @Override
    public Optional<Component> act(ServerPlayer player, Joinable s, Membership m, Optional<Member> member, String action) {
        if (!(s instanceof RivalRecord r) || member.isEmpty()) return Optional.empty();
        if (action.equals(GIVE)) {
            Optional<RivalRace.Goods> given = give(player, r);
            if (given.isEmpty()) return Optional.of(wants(r));
            remember(player, today(player).gives());
            int worth = NationExtrasConfig.JOIN_CONTRIBUTION.get();
            Memberships.taskDone(NationData.get(player.server), r, player.getUUID(), worth);
            return Optional.of(Component.translatable("message.tensura_anotherworld.allegiance.given", bundle(given.get(), given.get().count()), worth));
        }
        Optional<RivalRace.Goods> offer = share(player, r);
        int count = offer.map(g -> Dues.share(member.get().rank(), g.count())).orElse(0);
        if (count == 0) return Optional.of(Component.translatable("message.tensura_anotherworld.allegiance.no_share", r.name));
        remember(player, today(player).takesShare());
        Item item = item(offer.get());
        for (int left = count; left > 0; left -= item.getDefaultMaxStackSize()) {
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(item, Math.min(left, item.getDefaultMaxStackSize())));
        }
        return Optional.of(Component.translatable("message.tensura_anotherworld.allegiance.took", bundle(offer.get(), count)));
    }

    @Override
    public List<Component> lines(ServerPlayer player, Joinable s, Membership m, Member member) {
        if (!(s instanceof RivalRecord r)) return List.of();
        List<Component> out = new ArrayList<>();
        Dues.Day today = today(player);
        out.add(wants(r));
        out.add(Component.translatable("screen.tensura_anotherworld.allegiance.gifts", today.gave(), NationExtrasConfig.JOIN_GIFTS.get()));
        share(player, r).filter(g -> Dues.share(member.rank(), g.count()) > 0).ifPresent(g ->
                out.add(Component.translatable("screen.tensura_anotherworld.allegiance.share", bundle(g, Dues.share(member.rank(), g.count())))));
        return out;
    }

    // ---- goods -----------------------------------------------------------------------------------------------------

    /** Today's trade goods of the people: what a share is of. */
    private static Optional<RivalRace.Goods> share(ServerPlayer player, RivalRecord r) {
        return RivalDiplomacy.offered(r, player.serverLevel().getDayTime() / 24_000).filter(g -> item(g) != Items.AIR);
    }

    /** A bundle the people wants that the player carries whole. */
    private static Optional<RivalRace.Goods> carried(ServerPlayer player, RivalRecord r) {
        return RivalDiplomacy.race(r).wants().stream().filter(g -> item(g) != Items.AIR && player.getInventory().countItem(item(g)) >= g.count()).findFirst();
    }

    /** Takes such a bundle from the player. */
    private static Optional<RivalRace.Goods> give(ServerPlayer player, RivalRecord r) {
        Optional<RivalRace.Goods> goods = carried(player, r);
        goods.ifPresent(g -> player.getInventory().clearOrCountMatchingItems(x -> x.is(item(g)), g.count(), player.inventoryMenu.getCraftSlots()));
        return goods;
    }

    private static Component wants(RivalRecord r) {
        MutableComponent all = Component.empty();
        List<RivalRace.Goods> wants = RivalDiplomacy.race(r).wants();
        for (int i = 0; i < wants.size(); i++) all.append(i == 0 ? "" : ", ").append(bundle(wants.get(i), wants.get(i).count()));
        return Component.translatable("screen.tensura_anotherworld.allegiance.wants", all);
    }

    private static Component bundle(RivalRace.Goods g, int count) {
        return Component.literal(count + " ").append(item(g).getDescription());
    }

    private static Item item(RivalRace.Goods g) {
        ResourceLocation id = ResourceLocation.tryParse(g.item());
        return id == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
    }

    // ---- where and when --------------------------------------------------------------------------------------------

    private static boolean tooFar(ServerPlayer player, RivalRecord r) {
        return !player.level().dimension().equals(r.dimension) || player.distanceToSqr(Vec3.atCenterOf(r.seat)) > REACH * REACH;
    }

    private static Component far(RivalRecord r) {
        return Component.translatable("message.tensura_anotherworld.allegiance.far", r.name);
    }

    private static Dues.Day today(ServerPlayer player) {
        CompoundTag t = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(STATE);
        return new Dues.Day(t.getLong("day"), t.getInt("gave"), t.getBoolean("shared")).on(player.serverLevel().getDayTime() / 24_000);
    }

    private static void remember(ServerPlayer player, Dues.Day d) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG), t = new CompoundTag();
        t.putLong("day", d.day());
        t.putInt("gave", d.gave());
        t.putBoolean("shared", d.shared());
        kept.put(STATE, t);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }
}
