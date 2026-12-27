package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.nations.world.Pantry;
import nz.co.draconicartsautomata.nations.world.Travel;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.SubordinatesConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Stat;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Subordinates feed themselves. Tensura keeps no hunger for monsters (its food only heals, tames
 * and breeds them), so a subordinate has an appetite of its own that comes back every so often ({@code [appetite]} in
 * the config). Hungry, it eats from what it carries (Tensura's humanoid inventory, a mount's chests - never its worn or
 * held gear); with nothing to eat there it goes to the nearest food building of its master's nation (a restaurant, a
 * tavern) within range and eats from its pantry. What it eats counts for growth (meat, spider eyes, Charybdis meat),
 * and of the food at hand it picks what advances a skill it is growing into. A nation meal (citizens eat from the
 * stores) counts as its meal too.
 */
public final class Appetite {
    /** Not seen yet: the first round only starts its clock (nobody arrives hungry). */
    private static final long NEVER = Long.MIN_VALUE;
    /** How near the pantry's building middle it eats. */
    private static final double REACH_SQR = 3.5 * 3.5;

    /** When it last had a full meal (game time) and the last thing it ate (item id, "" for nothing yet). */
    public record State(long lastMeal, String food) {
        public static final State NEW = new State(NEVER, "");
        public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("last_meal").forGetter(State::lastMeal),
                Codec.STRING.optionalFieldOf("food", "").forGetter(State::food)).apply(i, State::new));

        /** Its clock has started (it has been seen once). */
        public boolean seen() {
            return lastMeal != NEVER;
        }
    }

    private Appetite() {
    }

    public static State state(LivingEntity sub) {
        return sub.getData(Subordinates.APPETITE);
    }

    /** Whether it wants a meal now. */
    public static boolean hungry(LivingEntity sub, long now) {
        State s = state(sub);
        return s.seen() && now - s.lastMeal() >= SubordinatesConfig.MEAL_INTERVAL.get();
    }

    /** Makes it hungry now (testing: {@code /subordinates appetite <target> hungry}). */
    public static void makeHungry(LivingEntity sub, long now) {
        sub.setData(Subordinates.APPETITE, new State(now - SubordinatesConfig.MEAL_INTERVAL.get(), state(sub).food()));
    }

    /** Once a second: hungry and not fighting, it eats what it carries, else heads for a pantry and eats there. */
    static void tick(Mob sub, UUID owner) {
        if (!(sub.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!state(sub).seen()) {
            sub.setData(Subordinates.APPETITE, new State(now, ""));
            return;
        }
        if (!hungry(sub, now) || SkillUse.foe(sub) != null) return;
        Optional<IItemHandler> pack = TensuraBridge.pack(sub);
        if (pack.isPresent() && eat(sub, List.of(pack.get()), now)) return;
        if (TensuraBridge.staysPut(sub) || sub.isPassenger()) return;           // told to stay: it waits
        Optional<Pantry.Place> place = Pantry.nearest(level, owner, sub.position(), SubordinatesConfig.PANTRY_RANGE.get(), Appetite::edible);
        if (place.isEmpty()) return;
        BlockPos at = place.get().at();
        if (Travel.reach(level, sub, at, REACH_SQR, at)) eat(sub, place.get().handlers(), now);
    }

    // ---- what it eats ----------------------------------------------------------------------------

    /** Foods that count for growth: meat, spider eyes, Charybdis meat. */
    public static boolean growthFood(ItemStack stack) {
        return !counts(stack).isEmpty();
    }

    /** The growth stats one item of {@code stack} adds to. */
    private static List<Stat> counts(ItemStack stack) {
        if (stack.is(Subordinates.CHARYBDIS_MEAT)) return List.of(Stat.CHARYBDIS, Stat.MEAT_EATEN);
        if (stack.is(Items.SPIDER_EYE)) return List.of(Stat.SPIDER_EYES_EATEN);
        if (stack.is(ItemTags.MEAT)) return List.of(Stat.MEAT_EATEN);
        return List.of();
    }

    /** What a subordinate eats: growth foods whatever their effects; other food without effects or food poisoning. */
    public static boolean edible(ItemStack stack) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food == null) return false;
        return growthFood(stack) || food.effects().isEmpty() && !stack.is(Tags.Items.FOODS_FOOD_POISONING);
    }

    private static int nutrition(ItemStack stack) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        return food == null ? 0 : food.nutrition();
    }

    /** The food stats of the skills it is growing into that still want more, the nearest skill's first. */
    static List<Stat> wanted(LivingEntity sub) {
        List<Stat> out = new ArrayList<>();
        for (Growth.Next n : Growth.next(sub)) {
            for (Map.Entry<Stat, double[]> e : n.needs().entrySet()) {
                Stat s = e.getKey();
                if ((s == Stat.MEAT_EATEN || s == Stat.SPIDER_EYES_EATEN || s == Stat.CHARYBDIS) && e.getValue()[0] < e.getValue()[1] && !out.contains(s)) out.add(s);
            }
        }
        return out;
    }

    /** Lower is better: the place among {@code wanted} of the nearest skill it advances (none: after them all). */
    private static int rank(ItemStack stack, List<Stat> wanted) {
        int best = wanted.size();
        for (Stat s : counts(stack)) {
            int i = wanted.indexOf(s);
            if (i >= 0 && i < best) best = i;
        }
        return best;
    }

    /**
     * Eats a meal from {@code from}, one item at a time - each time the item that advances the nearest skill it grows
     * into, else the most filling - until the meal's nutrition is reached or the food runs out. False if it found
     * nothing to eat.
     */
    static boolean eat(LivingEntity sub, List<IItemHandler> from, long now) {
        List<Stat> wanted = wanted(sub);
        int got = 0;
        List<ItemStack> eaten = new ArrayList<>();
        while (got < SubordinatesConfig.MEAL_NUTRITION.get()) {
            IItemHandler bestIn = null;
            int bestSlot = -1;
            ItemStack best = ItemStack.EMPTY;
            for (IItemHandler h : from) {
                for (int i = 0; i < h.getSlots(); i++) {
                    ItemStack s = h.getStackInSlot(i);
                    if (s.isEmpty() || !edible(s)) continue;
                    int r = rank(s, wanted), br = rank(best, wanted);
                    if (best.isEmpty() || r < br || r == br && nutrition(s) > nutrition(best)) {
                        bestIn = h;
                        bestSlot = i;
                        best = s;
                    }
                }
            }
            if (bestIn == null) break;
            ItemStack taken = bestIn.extractItem(bestSlot, 1, false);
            if (taken.isEmpty()) break;
            got += Math.max(1, nutrition(taken));
            eaten.add(taken);
        }
        if (eaten.isEmpty()) return false;
        ate(sub, eaten, got >= SubordinatesConfig.MEAL_NUTRITION.get(), now);
        sub.level().playSound(null, sub.getX(), sub.getY(), sub.getZ(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 1.0F, 1.0F);
        sub.gameEvent(GameEvent.EAT);
        return true;
    }

    /**
     * It ate {@code eaten} (a meal of its own, or a nation meal): meat, spider eyes and Charybdis meat are tallied, it
     * heals by the food's nutrition, and a full meal sets its clock.
     */
    public static void ate(LivingEntity sub, List<ItemStack> eaten, boolean full, long now) {
        if (Tracking.owner(sub) == null || eaten.isEmpty()) return;
        Tally t = sub.getData(Subordinates.TALLY);
        int heal = 0;
        for (ItemStack s : eaten) {
            for (Stat stat : counts(s)) t.add(stat, s.getCount());
            heal += nutrition(s) * s.getCount();
        }
        if (heal > 0) sub.heal(heal);
        State was = state(sub);
        String food = BuiltInRegistries.ITEM.getKey(eaten.getLast().getItem()).toString();
        Milestones.awardMaster(sub, "subordinate/fed");
        sub.setData(Subordinates.APPETITE, new State(full ? now : was.lastMeal(), food));
    }
}
