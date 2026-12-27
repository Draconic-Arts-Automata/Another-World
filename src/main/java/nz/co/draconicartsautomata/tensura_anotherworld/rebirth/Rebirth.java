package nz.co.draconicartsautomata.tensura_anotherworld.rebirth;

import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.command.RebirthCommands;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.core.Grade;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.core.Ladder;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.network.SoulPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.tensura.TensuraBridge;
import nz.co.draconicartsautomata.tensura_anotherworld.rebirth.world.Soul;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Rebirth: reincarnate to climb the soul grades ({@code docs/design/06-rebirth.md}). A lighter take on the
 * SlimeThrone Extras loop - no second quest system, no mixins: grades are data, requirements read Tensura's EP
 * and vanilla kill statistics, the reset is Tensura's own, locked skills are given back afterwards.
 */
public final class Rebirth {
    public static final String MOD_ID = "tensura_anotherworld";

    public static final DataRegistry<Grade> GRADES = new DataRegistry<>(MOD_ID, "rebirth/grade", "grade", Grade.CODEC);

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);
    /** A player's soul; copied on death, so it survives respawning. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Soul>> SOUL = ATTACHMENTS.register("soul",
            () -> AttachmentType.builder(() -> Soul.NEW).serialize(Soul.CODEC).copyOnDeath().build());

    public Rebirth(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, RebirthConfig.SPEC, "tensura_anotherworld-rebirth-server.toml");
        ATTACHMENTS.register(modBus);
        GRADES.listen().sync();
        modBus.addListener(SoulPayloads::register);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> RebirthCommands.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> refresh(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> refresh(event.getEntity()));
    }

    public static Ladder ladder() {
        return new Ladder(GRADES.all().values());
    }

    /** Re-applies the permanent grade bonus (attribute modifiers can be lost to resets and respawns). */
    public static void refresh(Player player) {
        if (player instanceof ServerPlayer sp) {
            TensuraBridge.applyBonus(sp, ladder().bonus(sp.getData(SOUL).grade()));
        }
    }
}
