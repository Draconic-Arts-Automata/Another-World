package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.ManasRaceInstance;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.SkillHelper;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.template.TensuraHumanoidEntity;
import io.github.manasmods.tensura.entity.template.TensuraMountEntity;
import io.github.manasmods.tensura.entity.template.subclass.INameEvolution;
import io.github.manasmods.tensura.entity.template.subclass.ISubordinate;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ability.IAbility;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.SubordinateHelper;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.ElementalEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.Subordinates;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GiftRules;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.GrowthRules;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Allies;

/** Every call into Tensura / ManasCore goes through here, so an API change touches one file. */
public final class TensuraBridge {
    /** Tensura's race classes live in {@code ...tensura.race.<family>}; the table's name for each family. */
    private static final String RACE_PACKAGE = "io.github.manasmods.tensura.race.";
    public static final String THOUGHT_COMMUNICATION = "tensura:thought_communication";

    private TensuraBridge() {
    }

    // ---- who is whose ----------------------------------------------------------------------------

    /**
     * The player a creature is a subordinate of: who named it (Tensura's permanent owner), else who tamed or owns it.
     * Null for players, summons and the borrowed (dominated, temporarily owned).
     */
    public static @Nullable UUID owner(LivingEntity entity) {
        if (entity instanceof Player) return null;
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence == null || existence.getSummoner() != null || existence.getTemporaryOwner() != null) return null;
        if (existence.getPermanentOwner() != null) return existence.getPermanentOwner();
        if (entity instanceof TamableAnimal tamable) return tamable.getOwnerUUID();
        return entity instanceof ISubordinate sub ? sub.getOwnerUUID() : null;
    }

    /** Whether the two are on one side (Tensura's ally rule: same owner, owner and subordinate...). */
    public static boolean allied(LivingEntity a, LivingEntity b) {
        return Allies.isAlly(a, b);
    }

    /** Its Tensura name, else what the game calls it. */
    public static String name(LivingEntity entity) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        String name = existence == null ? null : existence.getName();
        return name == null || name.isBlank() ? entity.getName().getString() : name;
    }

    public static double ep(LivingEntity entity) {
        return EnergyHelper.getMaxEP(entity);
    }

    /**
     * What it carries, without its worn and held gear: Tensura's humanoid inventory (goblins, orcs, lizardmen...) or a
     * mount's chests (direwolves...). Empty for creatures that carry nothing.
     */
    public static Optional<IItemHandler> pack(LivingEntity entity) {
        if (entity instanceof TensuraHumanoidEntity h && h.inventory != null) {
            return Optional.of(new RangedWrapper(new InvWrapper(h.inventory), h.getMiscSlots(), h.inventory.getContainerSize()));
        }
        if (entity instanceof TensuraMountEntity m && m.inventory != null && m.isChested()) {
            return Optional.of(new RangedWrapper(new InvWrapper(m.inventory), m.getMiscSlots(), m.inventory.getContainerSize()));
        }
        return Optional.empty();
    }

    /** Told to stay where it is (Tensura's sit / stay command). */
    public static boolean staysPut(LivingEntity entity) {
        return entity instanceof ISubordinate s && s.isOrderedToSit();
    }

    /** Whether its kind takes Tensura's commands (follow, stay...). */
    public static boolean commanded(LivingEntity entity) {
        return entity instanceof ISubordinate;
    }

    /** Told to wander about a place (Tensura's wander command). */
    public static boolean wanders(LivingEntity entity) {
        return entity instanceof ISubordinate s && s.isWandering() && !s.isOrderedToSit();
    }

    public static void follow(Mob entity) {
        SubordinateHelper.setFollow(entity);
    }

    public static void stay(Mob entity) {
        SubordinateHelper.setStay(entity);
    }

    /** Has it wander about {@code pos}; false if its kind can't (some tamed animals only know follow and sit). */
    public static boolean wander(Mob entity, BlockPos pos) {
        if (!(entity instanceof ISubordinate s)) return false;
        s.setWandering(true);
        if (!s.isWandering()) return false;
        s.setOrderedToSit(false);
        s.setInSittingPose(false);
        s.setWanderPos(pos);
        return true;
    }

    /** Its stance, by Tensura's number (0 neutral, 1 passive, 2 aggressive, 3 protect). */
    public static int stance(LivingEntity entity) {
        return entity instanceof ISubordinate s ? s.getBehaviour() : 0;
    }

    /** Sets its stance; false if its kind has none. Whatever it was fighting it lets go. */
    public static boolean setStance(Mob entity, int stance) {
        if (!(entity instanceof ISubordinate s)) return false;
        s.setBehaviour(stance);
        if (s.getBehaviour() != stance) return false;
        SubordinateHelper.removeTarget(entity);
        return true;
    }

    public static void dropTarget(Mob entity) {
        SubordinateHelper.removeTarget(entity);
    }

    /** Sends it at {@code foe} (creatures with a brain keep their target there). */
    public static void attack(Mob entity, LivingEntity foe) {
        entity.setTarget(foe);
        if (entity.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            entity.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, foe);
        }
    }

    // ---- races -----------------------------------------------------------------------------------

    /** Its Tensura race, if it has one (players, people, otherworlders...). */
    public static Optional<ResourceLocation> race(LivingEntity entity) {
        return RaceAPI.getRaceFrom(entity).getRace().map(ManasRaceInstance::getRaceId);
    }

    public static boolean raceExists(ResourceLocation id) {
        return RaceAPI.getRaceRegistry().get(id) != null;
    }

    public static Component raceName(ResourceLocation id) {
        ManasRace race = RaceAPI.getRaceRegistry().get(id);
        Component name = race == null ? null : race.getName();
        return name == null ? Component.literal(id.toString()) : name;
    }

    /** The stage of a creature that has them: a goblin named into a hobgoblin is at 1, a medium elemental too. */
    public static int evolutionStage(LivingEntity entity) {
        if (entity instanceof ElementalEntity e) return e.stage() - 1;
        return entity instanceof INameEvolution e ? e.getCurrentEvolutionState() : 0;
    }

    /** The race and the races it evolved from, nearest first (Tensura's lines, lengthened by the races module). */
    private static List<ManasRace> lineage(LivingEntity entity, ResourceLocation race) {
        List<ManasRace> out = new ArrayList<>();
        ManasRace start = RaceAPI.getRaceRegistry().get(race);
        if (start == null) return out;
        Set<ManasRace> seen = new HashSet<>();
        Deque<ManasRace> queue = new ArrayDeque<>(List.of(start));
        while (!queue.isEmpty() && out.size() < 64) {
            ManasRace r = queue.poll();
            if (!seen.add(r)) continue;
            out.add(r);
            queue.addAll(r.createDefaultInstance().getPreviousEvolutions(entity));
        }
        return out;
    }

    /**
     * The family the race belongs to, from itself or the nearest race it came from that has one: Tensura's (its race
     * package), or the line of our own that starts there.
     */
    public static Optional<String> family(LivingEntity entity, ResourceLocation race) {
        for (ManasRace r : lineage(entity, race)) {
            ResourceLocation id = RaceAPI.getRaceRegistry().getId(r);
            Optional<String> ours = id == null ? Optional.empty() : GrowthRules.lineFrom(id.toString());
            if (ours.isPresent()) return ours;
            String pkg = r.getClass().getPackageName();
            if (pkg.startsWith(RACE_PACKAGE) && !pkg.substring(RACE_PACKAGE.length()).contains(".")) {
                return Optional.of(pkg.substring(RACE_PACKAGE.length()));
            }
        }
        return Optional.empty();
    }

    /** Whether {@code race} is {@code wanted} or evolved from it ("Kijin+"). */
    public static boolean reached(LivingEntity entity, ResourceLocation race, String wanted) {
        ResourceLocation w = ResourceLocation.tryParse(wanted);
        if (w == null) return false;
        ManasRace target = RaceAPI.getRaceRegistry().get(w);
        return target != null && lineage(entity, race).contains(target);
    }

    // ---- skills ----------------------------------------------------------------------------------

    /** A learned skill as the Skills tab shows it. {@code learning}: still being learned (mastery below 0). */
    public record SkillInfo(String id, Component name, double mastery, int maxMastery, boolean toggleable, boolean toggled,
                            int modes, boolean learning, boolean temporary) {
    }

    private static @Nullable ManasSkill skill(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : SkillAPI.getSkillRegistry().get(rl);
    }

    public static boolean skillExists(String id) {
        return skill(id) != null;
    }

    public static Component skillName(String id) {
        ManasSkill s = skill(id);
        Component name = s == null ? null : s.getName();
        return name == null ? Component.literal(id) : name;
    }

    /** The skill's name as chat shows it (hover for its description). */
    public static Component skillChatName(String id) {
        ManasSkill s = skill(id);
        return s == null ? Component.literal(id) : s.getChatDisplayName(true);
    }

    public static boolean holds(LivingEntity entity, String id) {
        ManasSkill s = skill(id);
        return s != null && SkillAPI.getSkillsFrom(entity).getSkill(s).isPresent();
    }

    /** Holds it learned (not still learning it). */
    public static boolean holdsLearned(LivingEntity entity, String id) {
        ManasSkill s = skill(id);
        return s != null && SkillAPI.getSkillsFrom(entity).getSkill(s).filter(i -> i.getMastery() >= 0).isPresent();
    }

    public static boolean mastered(LivingEntity entity, String id) {
        ManasSkill s = skill(id);
        return s != null && SkillUtils.isSkillMastered(entity, s);
    }

    /** Learns the skill as Tensura's own gains give one (learned, at no mastery). False if held, refused, or it hasn't the magicules now. */
    public static boolean learn(LivingEntity entity, String id) {
        ManasSkill s = skill(id);
        return s != null && SkillAPI.getSkillsFrom(entity).getSkill(s).isEmpty() && affords(entity, s) && SkillHelper.learnSkill(entity, s);
    }

    /** As {@link #learn}, for a skill that wakes in someone by itself: it takes none of their magicules, however few they have. */
    public static boolean wake(LivingEntity entity, String id) {
        ManasSkill s = skill(id);
        if (s == null || SkillAPI.getSkillsFrom(entity).getSkill(s).isPresent()) return false;
        ManasSkillInstance woken = s.createDefaultInstance();
        woken.getOrCreateTag().putBoolean("NoMagiculeCost", true);
        return SkillHelper.learnSkill(entity, woken);
    }

    /**
     * Whether it has the magicules a skill takes when it is learned, and some to spare: Tensura takes them from what the
     * creature holds at that moment, and one left with none dies of it (a follower tired from a fight that learned).
     */
    public static boolean affords(LivingEntity entity, ManasSkill skill) {
        return !(skill instanceof TensuraSkill s) || magicules(entity) > s.getAcquiringMagiculeCost(skill.createDefaultInstance());
    }

    // ---- giving skills ---------------------------------------------------------------------------

    /** A skill a master could give away: mastered, of a kind that can be given; {@code use}: the magicules its dearest mode takes. */
    public record Giveable(String id, GiftRules.Kind kind, double use) {
    }

    public static List<Giveable> giveable(LivingEntity master) {
        List<Giveable> out = new ArrayList<>();
        for (ManasSkillInstance i : SkillAPI.getSkillsFrom(master).getLearnedSkills()) {
            if (i.isSubInstance() || i.isTemporarySkill() || !(i.getSkill() instanceof Skill s) || !SkillUtils.isSkillMastered(master, s)) continue;
            GiftRules.Kind kind = switch (s.getType()) {
                case COMMON, RESISTANCE -> GiftRules.Kind.COMMON;
                case EXTRA -> GiftRules.Kind.EXTRA;
                case UNIQUE -> GiftRules.Kind.UNIQUE;
                default -> null;                                    // born with, or an ultimate
            };
            if (kind == null) continue;
            double use = 0;
            for (int m = 0; m < i.getModes(); m++) use = Math.max(use, s.getMagiculeCost(master, i, m));
            out.add(new Giveable(i.getSkillId().toString(), kind, use));
        }
        return out;
    }

    /** Whether it bears a name this master gave it. */
    public static boolean namedBy(LivingEntity sub, LivingEntity master) {
        IExistence existence = TensuraStorages.getExistenceFrom(sub);
        return existence != null && existence.getName() != null && !existence.getName().isBlank() && master.getUUID().equals(existence.getPermanentOwner());
    }

    public static double magicules(LivingEntity entity) {
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        return existence == null ? 0 : existence.getMagicule();
    }

    /** Takes the magicules; false (and none taken) if there aren't as many. */
    public static boolean pay(LivingEntity entity, double magicules) {
        return !EnergyHelper.isOutOfEnergy(entity, 0.0, magicules);
    }

    /** Lowers the entity's magicule maximum by {@code share} of it (0: not at all). */
    public static void lowerMaximum(LivingEntity entity, double share) {
        AttributeInstance maximum = entity.getAttribute(TensuraAttributes.MAX_MAGICULE);
        if (maximum == null) return;
        ResourceLocation key = Subordinates.id("skill_gifts");
        AttributeModifier now = maximum.getModifier(key);
        if (now == null ? share <= 0 : now.amount() == -share) return;
        maximum.removeModifier(key);
        if (share <= 0) return;
        maximum.addTransientModifier(new AttributeModifier(key, -share, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        IExistence existence = TensuraStorages.getExistenceFrom(entity);
        if (existence == null || existence.getMagicule() <= maximum.getValue()) return;
        existence.setMagicule(maximum.getValue());
        existence.markDirty();
    }

    public static List<SkillInfo> skills(LivingEntity entity) {
        List<SkillInfo> out = new ArrayList<>();
        for (ManasSkillInstance i : SkillAPI.getSkillsFrom(entity).getLearnedSkills()) {
            if (i.isSubInstance()) continue;
            out.add(new SkillInfo(i.getSkillId().toString(), i.getSkill().getName() == null ? Component.literal(i.getSkillId().toString()) : i.getSkill().getName(),
                    i.getMastery(), i.getMaxMastery(), i.canBeToggled(entity), i.isToggled(), i.getModes(), i.getMastery() < 0, i.isTemporarySkill()));
        }
        return out;
    }

    /** Switches a toggleable skill on or off (as Tensura's toggle key does). */
    public static boolean toggle(LivingEntity entity, String id) {
        ManasSkill s = skill(id);
        if (s == null) return false;
        Optional<ManasSkillInstance> held = SkillAPI.getSkillsFrom(entity).getSkill(s);
        if (held.isEmpty() || !held.get().canBeToggled(entity)) return false;
        boolean on = !held.get().isToggled();
        held.get().setToggled(on);
        if (on) held.get().onToggleOn(entity);
        else held.get().onToggleOff(entity);
        SkillAPI.getSkillsFrom(entity).markDirty();
        return true;
    }

    public static Component modeName(LivingEntity entity, String id, int mode) {
        ManasSkill s = skill(id);
        if (s instanceof TensuraSkill t) {
            Optional<ManasSkillInstance> held = SkillAPI.getSkillsFrom(entity).getSkill(s);
            if (held.isPresent()) return t.getModeName(held.get(), mode);
        }
        return Component.literal(String.valueOf(mode + 1));
    }

    /** The modes of a held skill that can go into a preset slot. */
    public static List<Integer> slottableModes(LivingEntity entity, String id) {
        ManasSkill s = skill(id);
        List<Integer> out = new ArrayList<>();
        if (s == null) return out;
        Optional<ManasSkillInstance> held = SkillAPI.getSkillsFrom(entity).getSkill(s);
        if (held.isEmpty() || held.get().getMastery() < 0) return out;
        for (int m = 0; m < held.get().getModes(); m++) {
            if (!(s instanceof TensuraSkill t) || t.canBeSlotted(held.get(), entity, m)) out.add(m);
        }
        return out;
    }

    /** Whether the damage came from Tensura magic or a skill, and which: its id, or null. */
    public static @Nullable String abilitySkill(DamageSource source) {
        ManasSkillInstance used = ((TensuraDamageSource) (Object) source).tensura$getAbilityInstance();
        return used == null ? null : used.getSkillId().toString();
    }

    /** It knows Tensura magic. */
    public static boolean usesMagic(LivingEntity entity) {
        for (ManasSkillInstance i : SkillAPI.getSkillsFrom(entity).getLearnedSkills()) if (i.getSkill() instanceof Magic) return true;
        return false;
    }

    public static boolean undead(LivingEntity entity) {
        return RaceUtils.isUndead(entity);
    }

    /** Calls {@code cast} with each creature that casts Tensura magic (a press that goes through: off cooldown, allowed). */
    public static void onMagicCast(Consumer<LivingEntity> cast) {
        SkillEvents.ACTIVATE_SKILL.register((changeable, entity, keyNumber, mode) -> {
            ManasSkillInstance i = changeable.get();
            if (i != null && i.getSkill() instanceof Magic && !entity.level().isClientSide && i.canActivateSkill(entity, mode)
                    && (!i.onCoolDown(mode) || i.canIgnoreCoolDown(entity, mode))) cast.accept(entity);
            return EventResult.pass();
        });
    }

    // ---- presets ---------------------------------------------------------------------------------

    /** A preset slot: skill id ("" if empty) and mode. */
    public record Slot(String skill, int mode) {
        public boolean empty() {
            return skill.isEmpty();
        }
    }

    public static int presetCount(LivingEntity entity) {
        return TensuraStorages.getAbilityFrom(entity).getPresets().size();
    }

    public static List<String> presetNames(LivingEntity entity) {
        return List.copyOf(TensuraStorages.getAbilityFrom(entity).getAllPresetNames());
    }

    public static int activePreset(LivingEntity entity) {
        return TensuraStorages.getAbilityFrom(entity).getActivePreset();
    }

    public static void setActivePreset(LivingEntity entity, int preset) {
        IAbility ability = TensuraStorages.getAbilityFrom(entity);
        if (preset < 0 || preset >= ability.getPresets().size() || ability.getActivePreset() == preset) return;
        ability.setActivePreset(preset);
        ability.markDirty();
    }

    public static List<Slot> slots(LivingEntity entity, int preset) {
        List<Slot> out = new ArrayList<>();
        for (AbilitySlot s : TensuraStorages.getAbilityFrom(entity).getAbilitySlots(preset)) {
            ManasSkill skill = s.getSkill();
            ResourceLocation id = skill == null ? null : SkillAPI.getSkillRegistry().getId(skill);
            out.add(id == null || s.getMode() < 0 ? new Slot("", 0) : new Slot(id.toString(), s.getMode()));
        }
        return out;
    }

    /** Puts a skill's mode into a preset slot (an empty id clears it). */
    public static void setSlot(LivingEntity entity, int preset, int slot, String id, int mode) {
        IAbility ability = TensuraStorages.getAbilityFrom(entity);
        ability.setAbilitySlot(preset, slot, id.isEmpty() ? null : skill(id), id.isEmpty() ? 0 : mode);
        ability.markDirty();
    }

    // ---- using skills ----------------------------------------------------------------------------

    /** Whether the skill in the active preset's {@code slot} could be pressed now (learned, allowed, off cooldown). */
    public static boolean ready(LivingEntity entity, Slot slot) {
        ManasSkill s = skill(slot.skill());
        if (s == null) return false;
        Optional<ManasSkillInstance> held = SkillAPI.getSkillsFrom(entity).getSkill(s);
        if (held.isEmpty() || held.get().getMastery() < 0 || slot.mode() >= held.get().getModes()) return false;
        ManasSkillInstance i = held.get();
        return i.canActivateSkill(entity, slot.mode()) && (!i.onCoolDown(slot.mode()) || i.canIgnoreCoolDown(entity, slot.mode()));
    }

    /** Presses the ability key {@code key} for the slot's skill (Tensura's own path: activation event, cost, the press). */
    public static boolean press(LivingEntity entity, Slot slot, int key) {
        ManasSkill s = skill(slot.skill());
        if (s == null) return false;
        SkillStorage storage = SkillAPI.getSkillsFrom(entity);
        return storage.getSkill(s).map(i -> storage.startHoldSkill(i, key, slot.mode())).orElse(false);
    }

    /** Lets go of the key (the held skill fires or ends). */
    public static void release(LivingEntity entity, Slot slot, int key) {
        ManasSkill s = skill(slot.skill());
        if (s == null) return;
        SkillStorage storage = SkillAPI.getSkillsFrom(entity);
        storage.getSkill(s).ifPresent(i -> storage.handleSkillRelease(i, key, slot.mode(), false));
    }
}
