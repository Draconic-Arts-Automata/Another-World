package nz.co.draconicartsautomata.tensura_anotherworld.forms.world;

import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.FormDef;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.core.FormRules;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.network.FormPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.tensura.TensuraBridge;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;

/**
 * Keeps every creature's shown form current (server side, twice a second): players always, other creatures while
 * they carry a form state (forced shapes). A change resizes the body (vanilla scale attribute, when the form sets a
 * size), gives it the form's abilities and attributes, and is sent to everyone who sees the creature. Once a second
 * it also takes a held shift's upkeep and lets a Curse of Shapes strike.
 */
public final class FormTicker {
    private static final ResourceLocation SIZE = Forms.id("form_size");

    private FormTicker() {
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity e) || e.level().isClientSide || e.tickCount % 10 != 0) return;
        if (e.tickCount % 20 == 0) {
            Polymorph.curse(e);
            if (e.hasData(Forms.STATE)) Shifts.upkeep(e);
        }
        if (e instanceof Player || e.hasData(Forms.STATE)) update(e);
    }

    /** A player who starts seeing a creature learns its form. */
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity e && event.getEntity() instanceof ServerPlayer viewer && e.hasData(Forms.STATE)) {
            e.getData(Forms.STATE).current().ifPresent(form -> PacketDistributor.sendToPlayer(viewer, new FormPayloads.Sync(e.getId(), form)));
        }
    }

    /** Death ends forced shapes and shifts; the human-form choice and a shift's rest carry over. */
    public static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) return;
        Player player = event.getEntity();
        FormState state = player.getData(Forms.STATE);
        player.setData(Forms.STATE, state.withForced(Optional.empty(), 0).withShift(Optional.empty(), state.restUntil()));
    }

    public static void update(LivingEntity e) {
        FormState state = e.getData(Forms.STATE);
        if (state.forced().isPresent() && state.forcedUntil() > 0 && e.level().getGameTime() >= state.forcedUntil()) {
            state = state.withForced(Optional.empty(), 0);
        }
        List<FormRules.RaceForm> races = List.copyOf(Forms.RACES.all().values());
        Optional<String> race = TensuraBridge.race(e), kin = FormRules.of(race, races).flatMap(FormRules.RaceForm::kin);
        if (kin.isPresent() && !kin.equals(state.kin())) state = state.withKin(kin.get());
        Optional<String> form = FormRules.resolve(state.forced(), TensuraBridge.transformations(e), Shifts.form(state),
                race, state.human(), state.kin(), races, List.copyOf(Forms.TRANSFORMS.all().values()));
        Optional<FormDef> def = form.flatMap(Forms::form);
        // abilities and attributes: put on, taken off, or put back after a reload (transient modifiers aren't saved)
        Body.apply(e, def);
        if (form.equals(state.current())) {
            if (!state.equals(e.getData(Forms.STATE))) e.setData(Forms.STATE, state);
            AttributeInstance scale = e.getAttribute(Attributes.SCALE);
            if (def.flatMap(FormDef::scale).isPresent() && scale != null && scale.getModifier(SIZE) == null) resize(e, def);
            return;
        }
        e.setData(Forms.STATE, state.withCurrent(form));
        resize(e, def);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(e, new FormPayloads.Sync(e.getId(), form.orElse("")));
    }

    /** Sets the body to the form's absolute size, or back to whatever else decides it. */
    private static void resize(LivingEntity e, Optional<FormDef> def) {
        AttributeInstance scale = e.getAttribute(Attributes.SCALE);
        if (scale == null) return;
        scale.removeModifier(SIZE);
        def.flatMap(FormDef::scale).ifPresent(target ->
                scale.addTransientModifier(new AttributeModifier(SIZE, target - scale.getValue(), AttributeModifier.Operation.ADD_VALUE)));
    }

    public static void toggleHuman(ServerPlayer player) {
        FormState state = player.getData(Forms.STATE);
        player.setData(Forms.STATE, state.withHuman(!state.human()));
        update(player);
        player.displayClientMessage(Component.translatable(state.human() ? "message.tensura_anotherworld.true_form" : "message.tensura_anotherworld.human_form"), true);
    }

    /** Whether the creature is still to choose its animal. */
    public static boolean choosesKin(LivingEntity e) {
        return FormRules.choosesKin(e.getData(Forms.STATE).kin(), TensuraBridge.race(e), TensuraBridge.transformations(e),
                List.copyOf(Forms.RACES.all().values()), List.copyOf(Forms.TRANSFORMS.all().values()));
    }

    /** A beastfolk chooses its animal, once. */
    public static void chooseKin(ServerPlayer player, String kin) {
        if (!FormRules.KIN.contains(kin) || !choosesKin(player)) return;
        player.setData(Forms.STATE, player.getData(Forms.STATE).withKin(kin));
        update(player);
    }

    /** Forces {@code form} on a creature for {@code ticks} (0 = until cleared); a held shift ends (unrested). */
    public static void force(LivingEntity e, String form, int ticks) {
        long until = ticks <= 0 ? 0 : e.level().getGameTime() + ticks;
        Shifts.end(e, false, "message.tensura_anotherworld.shift.overridden");
        e.setData(Forms.STATE, e.getData(Forms.STATE).withForced(Optional.of(form), until));
        update(e);
    }

    public static void clear(LivingEntity e) {
        e.setData(Forms.STATE, e.getData(Forms.STATE).withForced(Optional.empty(), 0));
        update(e);
    }
}
