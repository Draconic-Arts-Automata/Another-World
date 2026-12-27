package nz.co.draconicartsautomata.tensura_anotherworld.subordinates.client;

import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.RosterView;
import nz.co.draconicartsautomata.tensura_anotherworld.subordinates.network.SubordinateView;
import net.minecraft.client.Minecraft;

/** Client entry points called from packet handlers (kept apart so servers never load screen classes). */
public final class SubordinatesClientHooks {
    private SubordinatesClientHooks() {
    }

    /** Opens a subordinate's screen (over the Character screen, when opened from it), or refreshes it if it's open. */
    public static void show(SubordinateView view) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SubordinateScreen screen && screen.id().equals(view.id())) screen.update(view);
        else mc.setScreen(new SubordinateScreen(view, mc.screen));
    }

    public static void list(RosterView view) {
        SubordinatesTab.receive(view);
    }
}
