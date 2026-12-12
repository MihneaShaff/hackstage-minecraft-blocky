package ro.nibiru.core.api.module;

import ro.nibiru.core.api.NibiruCoreApi;

/**
 * A feature built on the core (events, minigames, food…). Usually lives in its own plugin with
 * {@code depend: [NibiruCore]} and registers itself in {@code onEnable}:
 *
 * <pre>{@code
 * Nibiru.api().modules().register(this, new EventsModule());
 * }</pre>
 *
 * <p>The core calls {@link #enable} right away (main thread), {@link #reload} on {@code /nebuniru reload}, and
 * {@link #disable} when the owning plugin or the core shuts down, or on {@link ModuleRegistry#unregister}. A module
 * that throws from {@code enable} is marked {@link ModuleInfo.State#FAILED} and gets no further calls.
 */
public interface NibiruModule {

    /** Stable module id ({@link ro.nibiru.core.api.Ids}), e.g. {@code events}. Names the data folder and namespace. */
    String id();

    /** Start the module: load config, register listeners, commands, pack assets. */
    void enable(NibiruCoreApi api);

    /** Stop the module: cancel tasks, remove entities, save state. Must not throw. */
    void disable();

    /** Re-read config and data files. Called after the core reloaded its own files. Default: nothing. */
    default void reload() {
    }
}
