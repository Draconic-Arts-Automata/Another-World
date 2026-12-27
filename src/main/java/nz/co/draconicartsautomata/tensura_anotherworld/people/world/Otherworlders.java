package nz.co.draconicartsautomata.tensura_anotherworld.people.world;

import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.entity.template.subclass.IOtherworlder;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.storage.spirit.ISpiritWielder;
import nz.co.draconicartsautomata.nations.core.Skills;
import nz.co.draconicartsautomata.nations.people.PeopleConfig;
import nz.co.draconicartsautomata.nations.people.data.PeopleCodecs;
import nz.co.draconicartsautomata.nations.people.world.Lives;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.people.People;
import nz.co.draconicartsautomata.tensura_anotherworld.people.core.OtherworlderGift;
import nz.co.draconicartsautomata.tensura_anotherworld.people.tensura.TensuraPeople;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Otherworlder children (the story's children of incomplete summonings). Tensura's Summon Otherworlder fails now and
 * then and brings a child; once the summoning completes, that child becomes one of our people - an otherworlder child,
 * the summoner's to look after. Its magicules are unstable: each day they surge and hurt it more, it doesn't grow,
 * and the surge kills it in the end. It is saved the way the story saves them - a greater elemental comes to dwell in
 * it: someone who has passed the Colossus's trial brings the child to the Labyrinth's Praying Path and asks. A child so
 * saved wakes to a unique skill the day it is grown ({@link OtherworlderGift}), and is gifted at the work that goes with it.
 */
public final class Otherworlders {
    public static final String RACE = "tensura_anotherworld:otherworlder";
    /** On the person ({@link PersonEntity#extra()}): how far the instability has gone (0..1), the age it's held at. */
    private static final String INSTABILITY = "Instability", HELD_AGE = "HeldAge";
    /** On a grown one: the unique skill they woke to, and whether their settlement has found their talent yet. */
    private static final String GIFT = "Gift", TALENT_FOUND = "TalentFound";
    private static final ResourceLocation PRAYING_PATH = ResourceLocation.fromNamespaceAndPath("tensura", "labyrinth_praying_path");
    private static final List<Element> ELEMENTS = List.of(Element.FLAME, Element.WATER, Element.WIND, Element.EARTH, Element.LIGHT, Element.DARKNESS, Element.SPACE);

    private Otherworlders() {
    }

    public static boolean isOtherworlder(PersonEntity p) {
        return p.hasIdentity() && RACE.equals(p.identity().race());
    }

    /** Unstable: an otherworlder child no spirit dwells in yet. */
    public static boolean unstable(PersonEntity p) {
        return isOtherworlder(p) && level(p) >= 0 && !hasDwellingSpirit(p);
    }

    /** How far the instability has gone (0..1); -1 = not unstable. */
    private static double level(PersonEntity p) {
        return p.extra().contains(INSTABILITY) ? p.extra().getDouble(INSTABILITY) : -1;
    }

    /** The age an unstable child is held at (it doesn't grow); -1 = growing. */
    private static double heldAge(PersonEntity p) {
        return p.extra().contains(HELD_AGE) ? p.extra().getDouble(HELD_AGE) : -1;
    }

    private static void set(PersonEntity p, double instability, double heldAge) {
        if (instability < 0) p.extra().remove(INSTABILITY);
        else p.extra().putDouble(INSTABILITY, instability);
        if (heldAge < 0) p.extra().remove(HELD_AGE);
        else p.extra().putDouble(HELD_AGE, heldAge);
    }

    /** A child saved before people moved to the framework kept its state on itself: it moves into its extra data. */
    public static void load(PersonEntity p, CompoundTag saved) {
        if (saved.contains(INSTABILITY) && !p.extra().contains(INSTABILITY)) {
            set(p, saved.getDouble(INSTABILITY), saved.contains(HELD_AGE) ? saved.getDouble(HELD_AGE) : -1);
        }
    }

    static boolean hasDwellingSpirit(PersonEntity p) {
        ISpiritWielder spirits = TensuraStorages.getSpiritFrom(p);
        if (spirits == null) return false;
        for (Element e : ELEMENTS) {
            SpiritualMagic.SpiritLevel level = spirits.getSpiritLevel(e);
            if (level != null && level.getId() >= SpiritualMagic.SpiritLevel.GREATER.getId()) return true;
        }
        return false;
    }

    /** A failed summoning's child, once the summoning is done (it moves), becomes an otherworlder child of ours. */
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof AgeableMob mob) || !(mob instanceof IOtherworlder) || mob.tickCount % 20 != 0) return;
        if (!(mob.level() instanceof ServerLevel level) || !mob.isBaby() || mob.isNoAi()) return;
        IExistence existence = TensuraStorages.getExistenceFrom(mob);
        UUID summoner = existence == null ? null : existence.getTemporaryOwner();
        PeopleCodecs.Sex sex = level.random.nextBoolean() ? PeopleCodecs.Sex.MALE : PeopleCodecs.Sex.FEMALE;
        PersonEntity child = arrive(level, mob.position(), sex, summoner == null ? null : level.getPlayerByUUID(summoner));
        if (child != null) mob.discard();
    }

    /** An otherworlder child, unstable, looked after by {@code guardian} (may be null). */
    public static PersonEntity arrive(ServerLevel level, net.minecraft.world.phys.Vec3 pos, PeopleCodecs.Sex sex, Player guardian) {
        double age = PeopleConfig.CHILD_AT.get() + 2 + level.random.nextInt(3);
        PersonEntity child = Lives.spawn(level, RACE, sex, pos, age, null, null, null, Optional.empty(), 1);
        if (child == null) return null;
        set(child, 0, age);
        if (guardian != null) {
            child.tame(guardian);
            guardian.displayClientMessage(Component.translatable("tensura_anotherworld.otherworlder.arrived", child.getDisplayName()), false);
        }
        return child;
    }

    /** Each day: the surge (worse each day), no growing up, and in the end it is too much. */
    public static void daily(ServerLevel level, PersonEntity p) {
        if (!unstable(p)) {
            if (isOtherworlder(p) && p.stage().grownUp() && (p.extra().contains(GIFT) || hasDwellingSpirit(p) && awaken(level, p))) talent(level, p);
            return;
        }
        double instability = Math.min(1.0, level(p) + 1.0 / nz.co.draconicartsautomata.tensura_anotherworld.people.PeopleConfig.OTHERWORLDER_DAYS.get());
        set(p, instability, heldAge(p));
        if (heldAge(p) >= 0) p.setIdentity(p.identity().withBorn(level.getGameTime() - (long) (heldAge(p) * 24000)));   // doesn't grow
        level.sendParticles(ParticleTypes.WITCH, p.getX(), p.getY() + p.getBbHeight() / 2, p.getZ(), 30, 0.3, 0.4, 0.3, 0.05);
        p.setMood(p.mood() - 10);
        if (instability >= 1.0) {
            if (p.getOwner() instanceof Player guardian) guardian.displayClientMessage(Component.translatable("tensura_anotherworld.otherworlder.lost", p.getDisplayName()), false);
            p.hurt(level.damageSources().magic(), Float.MAX_VALUE);
        } else {
            p.hurt(level.damageSources().magic(), (float) (p.getMaxHealth() * instability * 0.5));
        }
    }

    /**
     * {@code player} asks a spirit to dwell in the child: they must have passed the Colossus's trial (Tensura's
     * labyrinth), and the child must be by the Praying Path. A greater elemental of one element comes to dwell in it;
     * the instability ends and it grows up as anyone does. The reason it can't be done, if it can't.
     */
    public static Optional<String> stabilise(Player player, PersonEntity child) {
        if (!unstable(child)) return Optional.of("tensura_anotherworld.otherworlder.stable");
        ISpiritWielder theirs = TensuraStorages.getSpiritFrom(player);
        if (theirs == null || !theirs.isColossusPassed()) return Optional.of("tensura_anotherworld.otherworlder.no_trial");
        if (!nearPrayingPath(child)) return Optional.of("tensura_anotherworld.otherworlder.not_at_path");
        ISpiritWielder spirits = TensuraStorages.getSpiritFrom(child);
        if (spirits == null) return Optional.of("tensura_anotherworld.otherworlder.stable");
        Element element = ELEMENTS.get(child.getRandom().nextInt(ELEMENTS.size()));
        spirits.setSpiritLevel(element, SpiritualMagic.SpiritLevel.GREATER);
        spirits.markDirty();
        set(child, -1, -1);                                                        // stable for good, and grows from here
        if (child.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.END_ROD, child.getX(), child.getY() + 1, child.getZ(), 60, 0.4, 0.8, 0.4, 0.05);
        }
        player.displayClientMessage(Component.translatable("tensura_anotherworld.otherworlder.saved", child.getDisplayName(), element.getName()), false);
        if (player instanceof ServerPlayer sp) TensuraPeople.award(sp, "spirit_dwelling");
        return Optional.empty();
    }

    /**
     * The child who was saved is grown: a unique skill wakes in them (one of the {@code people/otherworlder_gift} files), and
     * whoever looks after them is told. False when they have one already or the data holds none.
     */
    public static boolean awaken(ServerLevel level, PersonEntity p) {
        if (!isOtherworlder(p) || p.extra().contains(GIFT)) return false;
        OtherworlderGift gift = OtherworlderGift.pick(People.GIFTS.all().values(), Lives.rng());
        if (gift == null || !TensuraBridge.wake(p, gift.skill())) return false;
        TensuraBridge.toggle(p, gift.skill());                                  // one that works by itself is on from now
        p.extra().putString(GIFT, gift.skill());
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
        if (p.getOwner() instanceof ServerPlayer guardian) {
            guardian.sendSystemMessage(Component.translatable("tensura_anotherworld.otherworlder.grown", p.getDisplayName(), skillName(gift.skill())));
            TensuraPeople.award(guardian, "otherworlder_grown");
        }
        return true;
    }

    /** Their settlement finds what they are gifted at, once: that working skill rises. */
    private static void talent(ServerLevel level, PersonEntity p) {
        if (p.extra().getBoolean(TALENT_FOUND)) return;
        Skills.Kind talent = People.GIFTS.all().values().stream().filter(g -> g.skill().equals(p.extra().getString(GIFT))).findFirst()
                .map(OtherworlderGift::talent).orElse(null);
        if (talent == null) return;
        NationData data = NationData.get(level.getServer());
        for (NationRecord nation : data.all()) {
            NationRecord.Citizen c = nation.citizens.get(p.getUUID());
            if (c == null || c.skills == null) continue;
            c.skills = c.skills.with(talent, c.skills.get(talent) + nz.co.draconicartsautomata.tensura_anotherworld.people.PeopleConfig.OTHERWORLDER_TALENT.get());
            data.setDirty();
            p.extra().putBoolean(TALENT_FOUND, true);
            return;
        }
    }

    /** The unique skill a grown otherworlder woke to, by name. */
    public static Optional<Component> gift(PersonEntity p) {
        return p.extra().contains(GIFT) ? Optional.of(skillName(p.extra().getString(GIFT))) : Optional.empty();
    }

    private static Component skillName(String id) {
        return Component.translatable(id.replace(':', '.').replaceFirst("\\.", ".skill."));
    }

    static boolean nearPrayingPath(PersonEntity child) {
        Block path = BuiltInRegistries.BLOCK.get(PRAYING_PATH);
        for (BlockPos pos : BlockPos.betweenClosed(child.blockPosition().offset(-6, -3, -6), child.blockPosition().offset(6, 3, 6))) {
            if (child.level().getBlockState(pos).is(path)) return true;
        }
        return false;
    }

    /** For a guardian's eyes: how far the instability has gone (0..1), or -1 when stable. */
    public static double instability(PersonEntity p) {
        return unstable(p) ? level(p) : -1;
    }
}
