package ro.nibiru.core.api.module;

/**
 * Read-only view of a registered module.
 *
 * @param id     module id
 * @param plugin name of the plugin that registered it
 * @param state  current state
 * @param error  last failure message, or {@code null}
 */
public record ModuleInfo(String id, String plugin, State state, String error) {

    public enum State {
        /** {@link NibiruModule#enable} returned normally. */
        ENABLED,
        /** {@code enable} or {@code reload} threw; see {@link #error()}. */
        FAILED,
        /** Disabled (owner plugin shutting down). */
        DISABLED
    }
}
