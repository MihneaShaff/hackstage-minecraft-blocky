package ro.nibiru.core.api.pack;

/** {@code resource-pack.mode} in the core config. */
public enum ResourcePackMode {
    /** The core sends the pack (url + sha1 from config) to every player on join. */
    CORE,
    /**
     * Another plugin (e.g. ItemsAdder) builds, hosts and sends the pack. The core never sends; module contributions
     * are still collected so they can be copied into that plugin's pack sources.
     */
    EXTERNAL,
    /** No server resource pack. */
    OFF
}
