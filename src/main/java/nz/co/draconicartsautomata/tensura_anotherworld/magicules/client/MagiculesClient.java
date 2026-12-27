package nz.co.draconicartsautomata.tensura_anotherworld.magicules.client;

import nz.co.draconicartsautomata.esicore.client.CharacterTabs;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.Magicules;
import nz.co.draconicartsautomata.tensura_anotherworld.magicules.registry.ModRegistries;
import net.minecraft.client.RecipeBookCategories;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterRecipeBookCategoriesEvent;

/** Client-only setup: machine screens and the Magicules tab of the Character screen. */
public final class MagiculesClient {
    public MagiculesClient(IEventBus modBus) {
        CharacterTabs.register(Magicules.MOD_ID + ":magicules", 30, MagiculeTab::new);
        modBus.addListener((RegisterMenuScreensEvent event) -> {
            event.register(ModRegistries.INFUSER_MENU.get(), InfuserScreen::new);
            event.register(ModRegistries.ALLOY_KILN_MENU.get(), AlloyKilnScreen::new);
        });
        // infusion recipes have no recipe book tab; without this the client logs a warning per recipe
        modBus.addListener((RegisterRecipeBookCategoriesEvent event) ->
                event.registerRecipeCategoryFinder(ModRegistries.INFUSION.get(), recipe -> RecipeBookCategories.UNKNOWN));
    }
}
