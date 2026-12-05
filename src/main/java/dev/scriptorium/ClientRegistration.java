package dev.scriptorium;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = Scriptorium.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientRegistration {
    @SubscribeEvent public static void screens(RegisterMenuScreensEvent event) {
        event.register(ScholarComfort.MENU.get(),ComfortScreen::new);
        event.register(Archivist.MENU.get(),RebindingScreen::new);
        event.register(ArchiveTable.MENU.get(), ArchiveScreen::new);
        event.register(Scriptorium.CATALOGUE.get(), CatalogueScreen::new);
    }
}
