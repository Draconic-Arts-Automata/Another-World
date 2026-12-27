package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.world;

import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.core.Command;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.tensura.TensuraBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * What a master does on a subordinate's Skills tab: switch a skill on or off, put a skill into a preset slot, change a
 * slot's mode, empty it, make a preset the active one.
 */
public final class SubordinateActions {
    /** An action's outcome: a translation key and its arguments; {@code ok} false = refused. */
    public record Result(boolean ok, String key, List<String> args) {
        static Result ok(String key, Object... args) {
            return new Result(true, key, Arrays.stream(args).map(String::valueOf).toList());
        }

        static Result refused(String key, Object... args) {
            return new Result(false, key, Arrays.stream(args).map(String::valueOf).toList());
        }
    }

    private static final String P = "message.tensura_anotherworld.subordinates.";

    private SubordinateActions() {
    }

    /** Whether {@code player} may act on it: it's theirs. */
    public static boolean mine(ServerPlayer player, LivingEntity sub) {
        UUID owner = TensuraBridge.owner(sub);
        return owner != null && owner.equals(player.getUUID());
    }

    /**
     * Runs one action: {@code toggle <skill>}, {@code slot <skill>} (into the preset's first empty slot),
     * {@code mode <slot>} (the slot's next mode), {@code clear <slot>}, {@code activate},
     * {@code order <command>}, {@code gift <skill>} ({@link Gifts}); {@code preset} is the preset
     * shown. Null for anything else (a plain refresh).
     */
    public static @Nullable Result act(ServerPlayer player, LivingEntity sub, String action, String arg, int preset) {
        if (!mine(player, sub)) return Result.refused(P + "not_yours");
        if (preset < 0 || preset >= TensuraBridge.presetCount(sub)) preset = TensuraBridge.activePreset(sub);
        return switch (action) {
            case "toggle" -> toggle(sub, arg);
            case "slot" -> {
                Result result = slot(sub, arg, preset);
                if (result.ok()) Milestones.award(player, "subordinate/preset");
                yield result;
            }
            case "mode" -> mode(sub, preset, index(arg));
            case "clear" -> clear(sub, preset, index(arg));
            case "activate" -> {
                TensuraBridge.setActivePreset(sub, preset);
                yield Result.ok(P + "activated", TensuraBridge.presetNames(sub).get(preset));
            }
            case "gift" -> Gifts.give(player, sub, arg);
            case "order" -> Command.byId(arg).map(c -> Orders.command(player, sub, c)).orElse(null);
            default -> null;
        };
    }

    private static int index(String arg) {
        try {
            return Integer.parseInt(arg.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static Result toggle(LivingEntity sub, String skill) {
        if (!TensuraBridge.toggle(sub, skill)) return Result.refused(P + "no_toggle", TensuraBridge.skillName(skill).getString());
        return Result.ok(P + "toggled", TensuraBridge.skillName(skill).getString());
    }

    private static Result slot(LivingEntity sub, String skill, int preset) {
        List<Integer> modes = TensuraBridge.slottableModes(sub, skill);
        if (modes.isEmpty()) return Result.refused(P + "not_slottable", TensuraBridge.skillName(skill).getString());
        List<TensuraBridge.Slot> slots = TensuraBridge.slots(sub, preset);
        for (int i = 0; i < slots.size(); i++) {
            if (!slots.get(i).empty()) continue;
            TensuraBridge.setSlot(sub, preset, i, skill, modes.getFirst());
            return Result.ok(P + "slotted", TensuraBridge.skillName(skill).getString(), i + 1);
        }
        return Result.refused(P + "preset_full");
    }

    private static Result mode(LivingEntity sub, int preset, int slot) {
        List<TensuraBridge.Slot> slots = TensuraBridge.slots(sub, preset);
        if (slot < 0 || slot >= slots.size() || slots.get(slot).empty()) return Result.refused(P + "empty_slot");
        TensuraBridge.Slot s = slots.get(slot);
        List<Integer> modes = TensuraBridge.slottableModes(sub, s.skill());
        if (modes.isEmpty()) return Result.refused(P + "not_slottable", TensuraBridge.skillName(s.skill()).getString());
        int next = modes.get((Math.max(0, modes.indexOf(s.mode())) + 1) % modes.size());
        TensuraBridge.setSlot(sub, preset, slot, s.skill(), next);
        return Result.ok(P + "mode", TensuraBridge.modeName(sub, s.skill(), next).getString());
    }

    private static Result clear(LivingEntity sub, int preset, int slot) {
        if (slot < 0 || slot >= TensuraBridge.slots(sub, preset).size()) return Result.refused(P + "empty_slot");
        TensuraBridge.setSlot(sub, preset, slot, "", 0);
        return Result.ok(P + "cleared", slot + 1);
    }
}
