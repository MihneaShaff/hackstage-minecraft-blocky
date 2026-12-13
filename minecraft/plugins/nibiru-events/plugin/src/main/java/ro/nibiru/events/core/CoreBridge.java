package ro.nibiru.events.core;

import java.util.Optional;
import ro.nibiru.core.api.Nibiru;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.module.ModuleInfo;
import ro.nibiru.events.NibiruEventsPlugin;

/**
 * Entry point into the NibiruCore integration. {@link NibiruEventsPlugin} loads this class by reflection, and only
 * when NibiruCore is enabled, so the plugin never needs the core's classes when it runs alone.
 */
public final class CoreBridge {

    private CoreBridge() {
    }

    /**
     * Registers NibiruEvents as the core module {@value EventsModule#ID}.
     *
     * @return a short status for the log
     */
    public static String connect(NibiruEventsPlugin plugin) {
        Optional<NibiruCoreApi> api = Nibiru.find();
        if (api.isEmpty()) {
            return "NibiruCore e pornit, dar nu ofera API-ul (versiune veche?). Raman independent.";
        }
        ModuleInfo info = api.get().modules().register(plugin, new EventsModule(plugin));
        return switch (info.state()) {
            case ENABLED -> "Modulul '" + info.id() + "' e activ in NibiruCore " + api.get().version() + ".";
            case FAILED -> "Modulul '" + info.id() + "' a esuat in NibiruCore: " + info.error();
            case DISABLED -> "Modulul '" + info.id() + "' e oprit in NibiruCore.";
        };
    }
}
