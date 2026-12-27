package nz.co.draconicartsautomata.tensura_anotherworld.forms.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.Forms;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.FormState;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.FormTicker;
import nz.co.draconicartsautomata.tensura_anotherworld.forms.world.Shifts;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Optional;

/**
 * What the Form tab shows: the body shown now, the race (named by Tensura), whether the human form is chosen,
 * active transformations, a forced shape with its seconds left (0 = until cleared), the shift held, the shifts on
 * offer, how long shifting still rests, and whether a beastfolk is still to choose its animal.
 */
public record FormView(Optional<String> form, Optional<Component> race, boolean human, List<String> transformations,
                       Optional<String> forced, int forcedSeconds, Optional<String> shift, List<String> shifts, int restSeconds, boolean choosesKin) {
    public static final Codec<FormView> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("form").forGetter(FormView::form),
            ComponentSerialization.CODEC.optionalFieldOf("race").forGetter(FormView::race),
            Codec.BOOL.fieldOf("human").forGetter(FormView::human),
            Codec.STRING.listOf().fieldOf("transformations").forGetter(FormView::transformations),
            Codec.STRING.optionalFieldOf("forced").forGetter(FormView::forced),
            Codec.INT.fieldOf("forced_seconds").forGetter(FormView::forcedSeconds),
            Codec.STRING.optionalFieldOf("shift").forGetter(FormView::shift),
            Codec.STRING.listOf().fieldOf("shifts").forGetter(FormView::shifts),
            Codec.INT.fieldOf("rest_seconds").forGetter(FormView::restSeconds),
            Codec.BOOL.optionalFieldOf("chooses_kin", false).forGetter(FormView::choosesKin)).apply(i, FormView::new));

    public static FormView of(LivingEntity e) {
        FormState state = e.getData(Forms.STATE);
        long left = state.forcedUntil() > 0 ? Math.max(0, state.forcedUntil() - e.level().getGameTime()) / 20 : 0;
        return new FormView(state.current(), TensuraBridge.raceName(e), state.human(), TensuraBridge.transformations(e),
                state.forced(), (int) left, state.shift(), Shifts.offered(e),
                (int) (Math.max(0, state.restUntil() - e.level().getGameTime()) / 20), FormTicker.choosesKin(e));
    }
}
