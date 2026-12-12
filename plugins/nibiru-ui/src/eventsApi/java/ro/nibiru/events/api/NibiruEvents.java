package ro.nibiru.events.api;

/**
 * Signatures only, so that NibiruUI compiles without the NibiruEvents sources: this folder never goes into the jar, at
 * run time the plugin brings the real classes. Copied from NibiruEvents 0.2.0 (feature/events-stage-fx-core), only
 * what {@code EventsStage} calls. Once that module is on main, depend on its api project and delete this folder.
 */
public final class NibiruEvents {
    private NibiruEvents() {
    }

    /** Throws IllegalStateException while the plugin is not running. */
    public static NibiruEventsApi api() {
        throw new UnsupportedOperationException();
    }
}
