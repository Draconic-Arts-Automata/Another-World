package nz.co.draconicartsautomata.tensura_anotherworld.people.tensura;

import nz.co.draconicartsautomata.nations.api.PeopleHooks;
import nz.co.draconicartsautomata.nations.people.core.RaceDef;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.people.People;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.Hamlets;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.Otherworlders;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.Outfits;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.RacePerson;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.world.Gifted;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * SlimePack's side of the framework's people: a person's race is a Tensura race (its EP, skills and body follow),
 * otherworlder children and their spirit, the hamlets' households, what they wear ({@link Outfits}), and People's quiet advancements
 * ({@code data/tensura_anotherworld/advancement/<id>.json}; quests check them).
 */
public final class TensuraPeople implements PeopleHooks {
    @Override
    public void identified(PersonEntity person, RaceDef race) {
        TensuraBridge.setRace(person, race.body());
        TensuraBridge.showBody(person);
    }

    @Override
    public void daily(ServerLevel level, PersonEntity person) {
        Otherworlders.daily(level, person);
    }

    @Override
    public boolean settle(ServerLevel level, PersonEntity person) {
        return person instanceof RacePerson one && one.settle(level) || Hamlets.settle(level, person);
    }

    @Override
    public List<String> actions(ServerPlayer player, PersonEntity person) {
        return Otherworlders.unstable(person) ? List.of("spirit") : List.of();
    }

    @Override
    public boolean act(ServerPlayer player, PersonEntity person, String action) {
        if (!action.equals("spirit")) return false;
        Otherworlders.stabilise(player, person).ifPresent(key -> player.displayClientMessage(Component.translatable(key), true));
        return true;
    }

    @Override
    public Optional<Component> note(PersonEntity person) {
        double instability = Otherworlders.instability(person);
        return instability < 0 ? Otherworlders.gift(person).<Component>map(g -> Component.translatable("screen.tensura_anotherworld.people.gift", g))
                .or(() -> Gifted.note(person))
                : Optional.of(Component.translatable("screen.tensura_anotherworld.people.unstable", (int) Math.round(instability * 100)));
    }

    @Override
    public String info(PersonEntity person) {
        return " | instability " + String.format(Locale.ROOT, "%.2f", Otherworlders.instability(person));
    }

    @Override
    public List<String> outfit(PersonEntity person) {
        return Outfits.of(person);
    }

    @Override
    public void load(PersonEntity person, CompoundTag saved) {
        Otherworlders.load(person, saved);
    }

    @Override
    public void milestone(ServerPlayer player, PersonEntity person, String what) {
        award(player, what);
    }

    /** Grants one of People's quiet advancements, if the pack has it. */
    public static void award(ServerPlayer player, String id) {
        Milestones.award(player, id);
    }
}
