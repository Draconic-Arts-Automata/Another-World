package nz.co.draconicartsautomata.tensura_anotherworld.people.command;

import com.mojang.brigadier.CommandDispatcher;
import io.github.manasmods.tensura.storage.TensuraStorages;
import nz.co.draconicartsautomata.nations.people.data.PeopleCodecs;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.people.world.Otherworlders;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/**
 * Operator / test tools for otherworlder children, under the framework's {@code /people}: {@code otherworlder} (a child
 * arrives, the executor its guardian), {@code stabilise <child>}, {@code trial} (marks the executor as having passed
 * the Colossus's trial), {@code awaken <person>} (a grown otherworlder's unique skill wakes now).
 */
public final class OtherworlderCommands {
    private OtherworlderCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("people").requires(s -> s.hasPermission(2))
                .then(Commands.literal("otherworlder").executes(c -> {
                    Player guardian = c.getSource().getEntity() instanceof Player pl ? pl : null;
                    PersonEntity child = Otherworlders.arrive(c.getSource().getLevel(), c.getSource().getPosition(), PeopleCodecs.Sex.FEMALE, guardian);
                    if (child == null) return 0;
                    c.getSource().sendSuccess(() -> Component.literal("arrived " + child.getUUID() + " " + child.identity().fullName()), false);
                    return 1;
                }))
                .then(Commands.literal("trial").executes(c -> {
                    var spirits = TensuraStorages.getSpiritFrom(c.getSource().getPlayerOrException());
                    spirits.setColossusPassed(true);
                    spirits.markDirty();
                    return 1;
                }))
                .then(Commands.literal("awaken").then(Commands.argument("person", EntityArgument.entity()).executes(c -> {
                    if (!(EntityArgument.getEntity(c, "person") instanceof PersonEntity p) || !p.hasIdentity()) throw EntityArgument.NO_ENTITIES_FOUND.create();
                    boolean woke = Otherworlders.awaken(c.getSource().getLevel(), p);
                    c.getSource().sendSuccess(() -> Component.literal(woke ? "awakened: " : "not awakened").append(Otherworlders.gift(p).orElse(Component.empty())), false);
                    return woke ? 1 : 0;
                })))
                .then(Commands.literal("stabilise").then(Commands.argument("person", EntityArgument.entity()).executes(c -> {
                    if (!(EntityArgument.getEntity(c, "person") instanceof PersonEntity p) || !p.hasIdentity()) throw EntityArgument.NO_ENTITIES_FOUND.create();
                    Optional<String> no = Otherworlders.stabilise(c.getSource().getPlayerOrException(), p);
                    c.getSource().sendSuccess(() -> Component.literal(no.map(k -> "not: " + k).orElse("stabilised")), false);
                    return no.isEmpty() ? 1 : 0;
                }))));
    }
}
