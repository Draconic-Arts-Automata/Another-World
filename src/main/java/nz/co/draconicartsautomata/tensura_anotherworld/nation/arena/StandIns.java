package nz.co.draconicartsautomata.tensura_anotherworld.nation.arena;

import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.nations.match.Matches;
import nz.co.draconicartsautomata.tensura_anotherworld.TensuraAnotherWorld;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.arena.core.StandInRule;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.tensura.TensuraBridge;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Those who come for one match, made as strong as whoever they are measured by: by what that one's best weapon really does, their EP, and
 * what their armour really keeps off ({@link StandInRule}).
 */
final class StandIns {
    static final DataRegistry<StandInRule> RULES = new DataRegistry<>(TensuraAnotherWorld.MOD_ID, "nation/stand_in", "stand-in rule", StandInRule.CODEC);
    private static final ResourceLocation RULE = ResourceLocation.fromNamespaceAndPath(TensuraAnotherWorld.MOD_ID, "match");

    private StandIns() {
    }

    static void register(IEventBus bus) {
        RULES.listen();
        bus.addListener(StandIns::pierce);
    }

    /** Asked before anything looks at a blow: a resistance stops small blows altogether, so a rival's would never hurt. */
    private static void pierce(EntityInvulnerabilityCheckEvent event) {
        DamageSource source = event.getSource();
        if (event.getEntity().level().isClientSide() || source.getEntity() == null || !Matches.standIn(source.getEntity())) return;
        TensuraDamageSource t = (TensuraDamageSource) (Object) source;
        RULES.get(RULE).ifPresent(rule -> {
            if (t.tensura$getResistanceBypassLevel() < rule.pierce()) t.tensura$setResistanceBypassLevel((float) rule.pierce());
        });
    }

    static void liken(Mob standIn, double near, LivingEntity against) {
        StandInRule rule = RULES.get(RULE).orElse(null);
        if (rule == null || !(against.level() instanceof ServerLevel level)) return;
        double ep = Math.max(1, EnergyHelper.getMaxEP(against));
        TensuraBridge.energy(standIn, ep * near);
        hold(standIn, rule.weapon(ep * near));

        DamageSource theirs = against instanceof Player p ? against.damageSources().playerAttack(p) : against.damageSources().mobAttack(against);
        double armour = value(standIn, Attributes.ARMOR, 0), tough = value(standIn, Attributes.ARMOR_TOUGHNESS, 0);
        double best = 0, health = 0;
        for (ItemStack weapon : weapons(against)) {
            double blow = with(against, Attributes.ATTACK_DAMAGE, weapon, 1);
            blow = EnchantmentHelper.modifyDamage(level, weapon, standIn, theirs, (float) blow);
            blow = CombatRules.getDamageAfterAbsorb(standIn, (float) blow, theirs, (float) armour, (float) tough);
            double speed = against instanceof Player ? with(against, Attributes.ATTACK_SPEED, weapon, 4) : 1;
            if (blow * Math.min(2, speed) <= best) continue;
            best = blow * Math.min(2, speed);
            health = rule.health(blow, speed, ep, near);
        }
        set(standIn, Attributes.MAX_HEALTH, Math.max(health, 10));
        standIn.setHealth(standIn.getMaxHealth());
        set(standIn, Attributes.KNOCKBACK_RESISTANCE, rule.steady());

        DamageSource ours = standIn.damageSources().mobAttack(standIn);
        double wears = value(against, Attributes.ARMOR, 0), toughness = value(against, Attributes.ARMOR_TOUGHNESS, 0);
        float wards = EnchantmentHelper.getDamageProtection(level, against, ours);
        set(standIn, Attributes.ATTACK_DAMAGE, rule.blow(against.getMaxHealth(), x -> CombatRules.getDamageAfterMagicAbsorb(
                CombatRules.getDamageAfterAbsorb(against, (float) x, ours, (float) wears, (float) toughness), wards), near));
    }

    /** What they could strike with: a player all they carry, another what they hold. */
    private static List<ItemStack> weapons(LivingEntity e) {
        List<ItemStack> out = new ArrayList<>(List.of(e.getMainHandItem()));
        if (e instanceof Player p) for (ItemStack s : p.getInventory().items) if (!s.isEmpty()) out.add(s);
        return out;
    }

    /** An attribute as it would be with this in the main hand. */
    private static double with(LivingEntity e, Holder<Attribute> what, ItemStack held, double otherwise) {
        return value(e, what, otherwise) - adds(e.getMainHandItem(), what) + adds(held, what);
    }

    private static double adds(ItemStack stack, Holder<Attribute> what) {
        double[] sum = {0};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, by) -> {
            if (attribute.equals(what) && by.operation() == AttributeModifier.Operation.ADD_VALUE) sum[0] += by.amount();
        });
        return sum[0];
    }

    private static void hold(Mob mob, String item) {
        ResourceLocation id = item.isEmpty() || !mob.getMainHandItem().isEmpty() ? null : ResourceLocation.tryParse(item);
        if (id != null) BuiltInRegistries.ITEM.getOptional(id).ifPresent(i -> mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(i)));
    }

    private static double value(LivingEntity e, Holder<Attribute> what, double otherwise) {
        return e.getAttributes().hasAttribute(what) ? e.getAttributeValue(what) : otherwise;
    }

    /** So that it comes to {@code to} with what they hold; the weapon counts from the first tick in the world on. */
    private static void set(Mob mob, Holder<Attribute> what, double to) {
        AttributeInstance i = mob.getAttribute(what);
        if (i != null) i.setBaseValue(Math.max(0, to - adds(mob.getMainHandItem(), what)));
    }
}
