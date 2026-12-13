package ro.nibiru.events.api;

import java.util.Objects;

/** Acces static la API-ul Nibiru, setat de pluginul core la pornire. */
public final class NibiruEvents {

    private static NibiruEventsApi api;

    private NibiruEvents() {
    }

    public static NibiruEventsApi api() {
        if (api == null) {
            throw new IllegalStateException("NibiruEvents nu este pornit inca.");
        }
        return api;
    }

    /** Apelat doar de pluginul core. */
    public static void register(NibiruEventsApi instance) {
        api = Objects.requireNonNull(instance, "instance");
    }

    /** Apelat doar de pluginul core, la oprire. */
    public static void unregister() {
        api = null;
    }
}
