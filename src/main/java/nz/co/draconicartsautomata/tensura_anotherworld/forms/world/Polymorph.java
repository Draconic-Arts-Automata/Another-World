package nz.co.draconicartsautomata.tensura_anotherworld.forms.world;

import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.FormDef;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Turning creatures into something small for a while: polymorph scrolls, and the Curse of Shapes on worn armour,
 * which now and then does it to its wearer. The shape comes from the forms marked {@code polymorph}.
 */
public final class Polymorph {
    public static final ResourceKey<Enchantment> CURSE = ResourceKey.create(Registries.ENCHANTMENT, Forms.id("curse_of_shapes"));
    public static final int SCROLL_SECONDS = 60;
    public static final int CURSE_SECONDS = 30;
    /** Gamerule {@code formsCurseOdds}: the curse strikes about once in this many seconds of wearing it (default 900). */
    public static GameRules.Key<GameRules.IntegerValue> CURSE_ODDS;

    private Polymorph() {
    }

    public static void registerRules() {
        CURSE_ODDS = GameRules.register("formsCurseOdds", GameRules.Category.PLAYER, GameRules.IntegerValue.create(900));
    }

    /** Forces a random polymorph shape (never the one it has) on the creature; false if there is none to give. */
    public static boolean polymorph(LivingEntity e, int seconds) {
        Optional<String> current = e.getData(Forms.STATE).current();
        List<String> pool = new ArrayList<>();
        for (Map.Entry<ResourceLocation, FormDef> f : Forms.FORMS.all().entrySet()) {
            String id = f.getKey().toString();
            if (f.getValue().polymorph() && !current.filter(id::equals).isPresent()) pool.add(id);
        }
        if (pool.isEmpty()) return false;
        pool.sort(null);
        FormTicker.force(e, pool.get(e.getRandom().nextInt(pool.size())), seconds * 20);
        if (e.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.WITCH, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 20, 0.4, 0.5, 0.4, 0.02);
            level.playSound(null, e.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.NEUTRAL, 1, 1.2f);
        }
        return true;
    }

    /** Once a second: armour with the Curse of Shapes may polymorph its wearer (not while already shaped). */
    static void curse(LivingEntity e) {
        Optional<Holder.Reference<Enchantment>> curse = e.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(CURSE);
        if (curse.isEmpty() || EnchantmentHelper.getEnchantmentLevel(curse.get(), e) <= 0) return;
        // (asking for the state would give every creature one - only the cursed get here)
        if (e.getData(Forms.STATE).forced().isPresent()) return;
        if (e.getRandom().nextInt(Math.max(1, e.level().getGameRules().getInt(CURSE_ODDS))) == 0 && polymorph(e, CURSE_SECONDS)
                && e instanceof ServerPlayer player) Milestones.award(player, "form/cursed");
    }
}
