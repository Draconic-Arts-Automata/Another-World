package nz.co.draconicartsautomata.tensura_anotherworld.forms.world;

import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.ShiftDef;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Our own transformations ({@link ShiftDef}): taking one, paying for it every second, and being forced out of it when
 * the magicules run out - or when something stronger takes the body (a Tensura transformation, a forced shape).
 */
public final class Shifts {
    private Shifts() {
    }

    public static Optional<ShiftDef> def(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Optional.empty() : Forms.SHIFTS.get(rl);
    }

    /** The form the creature's held shift gives, if it holds one. */
    public static Optional<String> form(FormState state) {
        return state.shift().flatMap(Shifts::def).map(ShiftDef::form);
    }

    /** Shift ids the creature may take (its awakenings allow them). */
    public static List<String> offered(LivingEntity e) {
        boolean lord = TensuraBridge.trueDemonLord(e), hero = TensuraBridge.trueHero(e);
        List<String> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, ShiftDef> s : Forms.SHIFTS.all().entrySet()) {
            if (s.getValue().allowed(lord, hero)) out.add(s.getKey().toString());
        }
        out.sort(null);
        return out;
    }

    /** Takes shift {@code id}, or reverts if the creature holds it already (which rests it). */
    public static void toggle(LivingEntity e, String id) {
        if (e.getData(Forms.STATE).shift().filter(id::equals).isPresent()) end(e, true, "message.tensura_anotherworld.shift.reverted");
        else start(e, id);
    }

    /** Takes shift {@code id}; the reason it can't, if it can't (also told to a player). */
    public static Optional<String> start(LivingEntity e, String id) {
        Optional<ShiftDef> def = def(id);
        FormState state = e.getData(Forms.STATE);
        Optional<String> blocked = def.isEmpty() ? Optional.of("message.tensura_anotherworld.shift.unknown")
                : state.shift().isPresent() ? Optional.of("message.tensura_anotherworld.shift.holding")
                : def.get().blocked(TensuraBridge.trueDemonLord(e), TensuraBridge.trueHero(e), TensuraBridge.magicules(e),
                        e.level().getGameTime(), state.restUntil(), state.forced().isPresent() || !TensuraBridge.transformations(e).isEmpty());
        if (blocked.isPresent()) {
            tell(e, Component.translatable(blocked.get(), Math.max(0, (state.restUntil() - e.level().getGameTime()) / 20)));
            return blocked;
        }
        // the first second is paid up front, so a shift is never free
        TensuraBridge.spend(e, def.get().upkeep());
        e.setData(Forms.STATE, state.withShift(Optional.of(id), state.restUntil()));
        FormTicker.update(e);
        if (e instanceof ServerPlayer player) Milestones.award(player, "form/" + ResourceLocation.parse(id).getPath());
        tell(e, Component.translatable("message.tensura_anotherworld.shift.taken"));
        return Optional.empty();
    }

    /** Ends the held shift; {@code rest} starts its cooldown. */
    public static void end(LivingEntity e, boolean rest, String message) {
        FormState state = e.getData(Forms.STATE);
        if (state.shift().isEmpty()) return;
        long restUntil = rest ? e.level().getGameTime() + 20L * state.shift().flatMap(Shifts::def).map(ShiftDef::cooldown).orElse(0)
                : state.restUntil();
        e.setData(Forms.STATE, state.withShift(Optional.empty(), restUntil));
        FormTicker.update(e);
        tell(e, Component.translatable(message));
    }

    /** Once a second while a shift is held: pay its upkeep, or be forced back. */
    static void upkeep(LivingEntity e) {
        FormState state = e.getData(Forms.STATE);
        Optional<ShiftDef> def = state.shift().flatMap(Shifts::def);
        if (state.shift().isEmpty()) return;
        if (def.isEmpty()) end(e, false, "message.tensura_anotherworld.shift.reverted");                // the data went away
        else if (state.forced().isPresent() || !TensuraBridge.transformations(e).isEmpty()) end(e, false, "message.tensura_anotherworld.shift.overridden");
        else if (!TensuraBridge.spend(e, def.get().upkeep())) end(e, true, "message.tensura_anotherworld.shift.spent");
    }

    private static void tell(LivingEntity e, Component message) {
        if (e instanceof Player player) player.displayClientMessage(message, true);
    }
}
