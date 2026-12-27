package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.tensura.effect.template.TensuraMobEffect;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.EnergyHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.Skills;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.registry.SkillsEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Making, changing and strengthening: earth into ore, power amplified, attack and defence traded. */
public final class Craft {
    /** The mineral chosen, by id, in the skill's own data. */
    private static final String MINERAL = "MineralId";

    private Craft() {
    }

    /**
     * Deus Ex Machina's Earth Element Manipulation: changes the composition of the earth into whatever mineral is
     * needed - the stone looked at (within {@code range}) becomes ore. Sneak to choose the mineral: the ore looked at,
     * or else the next of the list ({@link Minerals}); each costs {@code base} magicules times its worth.
     */
    public static Ability earthTransmutation(double base, int cooldown, double range) {
        return new Ability() {
            @Override
            public String id() {
                return "earth_transmutation";
            }

            @Override
            public double magicules() {
                return 0;                                           // by the mineral, below
            }

            @Override
            public int cooldown() {
                return cooldown;
            }

            @Override
            public boolean use(Use use) {
                LivingEntity u = use.user();
                CompoundTag tag = use.instance().getOrCreateTag();
                List<Minerals.Makes> all = Minerals.all();
                if (all.isEmpty()) return false;
                BlockHitResult hit = u.level().clip(new ClipContext(u.getEyePosition(), u.getEyePosition().add(u.getLookAngle().scale(range)),
                        ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, u));
                BlockPos pos = hit.getBlockPos();
                BlockState state = u.level().getBlockState(pos);
                boolean block = hit.getType() == HitResult.Type.BLOCK;
                if (u.isShiftKeyDown()) {
                    Minerals.Makes next = (block ? Minerals.of(all, state) : Optional.<Minerals.Makes>empty())
                            .orElseGet(() -> Minerals.after(all, tag.getString(MINERAL)));
                    tag.putString(MINERAL, next.id().toString());
                    use.instance().markDirty();
                    use.tell("tensura_anotherworld.earth.chosen", next.stone().getName(), String.format(Locale.ROOT, "%,.0f", base * next.mineral().cost()));
                    return false;
                }
                boolean deep = state.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
                if (!block || !deep && !state.is(BlockTags.STONE_ORE_REPLACEABLES)) {
                    use.fail("tensura_anotherworld.earth.no_stone");
                    return false;
                }
                Minerals.Makes m = Minerals.chosen(all, tag.getString(MINERAL));
                if (EnergyHelper.isOutOfEnergy(u, 0.0, base * m.mineral().cost())) return false;
                u.level().setBlockAndUpdate(pos, (deep ? m.deepslate() : m.stone()).defaultBlockState());
                use.level().sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.1);
                use.cast();
                return true;
            }
        };
    }

    /** The ally (or creature) looked at within {@code range}, or the user. */
    static LivingEntity allyOrSelf(Use use, double range) {
        LivingEntity t = use.target(range);
        return t != null && Allies.isAlly(use.user(), t) ? t : use.user();
    }

    /**
     * Raguel's Amplification on a creature: its power amplified, one level more each use within {@code seconds}
     * (Tensura's inspiration, up to level {@code max}). Past what the body can bear - one level per 10x of its EP over
     * 1,000, at least one - it burns with its own heat (Tensura's black burn), as the story warns.
     */
    public static Ability amplify(double magicules, int cooldown, double range, int seconds, int max) {
        return new Strikes.Simple("amplification", magicules, cooldown, use -> {
            LivingEntity t = allyOrSelf(use, range);
            MobEffectInstance now = t.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.INSPIRATION));
            int level = now == null ? 0 : Math.min(max - 1, now.getAmplifier() + 1);
            TensuraMobEffect.addEffect(t, new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.INSPIRATION), seconds * 20, level, false, true, true),
                    use.user(), use.instance().getSkill(), use.mode());
            int bearable = Math.max(1, (int) Math.floor(Math.log10(Math.max(10, EnergyHelper.getMaxEP(t)) / 1000)) + 1);
            if (level + 1 > bearable) {
                t.addEffect(new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.BLACK_BURN), seconds * 20, level + 1 - bearable), use.user());
            }
            use.tell("tensura_anotherworld.amplify.level", t.getDisplayName(), level + 1);
            use.cast();
            return true;
        });
    }

    /**
     * Raguel's Amplification on an attack: the user's next blow within {@code seconds} is amplified - x2, x4, x8...
     * for each level stacked (up to {@code max}).
     */
    public static Ability amplifyStrike(double magicules, int cooldown, int seconds, int max) {
        return new Strikes.Simple("amplified_strike", magicules, cooldown, use -> {
            MobEffectInstance now = use.user().getEffect(SkillsEffects.AMPLIFIED);
            int level = now == null ? 0 : Math.min(max - 1, now.getAmplifier() + 1);
            use.user().addEffect(new MobEffectInstance(SkillsEffects.AMPLIFIED, seconds * 20, level, false, true, true));
            use.tell("tensura_anotherworld.amplify.strike", (int) Math.pow(2, level + 1));
            use.cast();
            return true;
        });
    }

    /**
     * Haniel's Conversion: turns the power of attack into defence, or defence into attack - {@code share} of one
     * moved into the other. Each use steps: attack into defence, defence into attack, back to normal.
     */
    public static Ability conversion(double magicules, int cooldown, double share) {
        ResourceLocation key = Skills.id("conversion");
        return new Strikes.Simple("conversion", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            AttributeInstance attack = u.getAttribute(Attributes.ATTACK_DAMAGE), armour = u.getAttribute(Attributes.ARMOR);
            if (attack == null || armour == null) return false;
            attack.removeModifier(key);
            armour.removeModifier(key);
            CompoundTag tag = use.instance().getOrCreateTag();
            int stage = (tag.getInt("Conversion") + 1) % 3;
            tag.putInt("Conversion", stage);
            use.instance().markDirty();
            double a = attack.getValue(), d = armour.getValue();
            if (stage == 1) {
                attack.addPermanentModifier(new AttributeModifier(key, -a * share, AttributeModifier.Operation.ADD_VALUE));
                armour.addPermanentModifier(new AttributeModifier(key, a * share, AttributeModifier.Operation.ADD_VALUE));
            } else if (stage == 2) {
                armour.addPermanentModifier(new AttributeModifier(key, -d * share, AttributeModifier.Operation.ADD_VALUE));
                attack.addPermanentModifier(new AttributeModifier(key, d * share, AttributeModifier.Operation.ADD_VALUE));
            }
            use.tell("tensura_anotherworld.conversion." + stage);
            use.cast();
            return true;
        });
    }

    /**
     * Orpheus used on others: the user's Optimist given to an ally - its strength rises (Tensura's inspiration) for
     * {@code seconds}, at a much greater cost than on oneself.
     */
    public static Ability optimistGift(double magicules, int cooldown, double range, int seconds) {
        return new Strikes.Simple("optimist_gift", magicules, cooldown, use -> {
            LivingEntity t = use.target(range);
            if (t == null || !Allies.isAlly(use.user(), t)) {
                use.fail("tensura_anotherworld.ability.no_ally");
                return false;
            }
            TensuraMobEffect.addEffect(t, new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.INSPIRATION), seconds * 20, 1, false, true, true),
                    use.user(), use.instance().getSkill(), use.mode());
            use.cast();
            return true;
        });
    }
}
