package ro.nibiru.core.api.module;

import org.bukkit.plugin.Plugin;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** Registers {@link NibiruModule}s and drives their lifecycle. Main thread only. */
public interface ModuleRegistry {

    /**
     * Registers and enables a module. The module is disabled automatically when {@code owner} is disabled.
     *
     * @return the module's state after {@code enable} ({@link ModuleInfo.State#FAILED} if it threw)
     * @throws IllegalArgumentException if the id is invalid
     * @throws IllegalStateException    if another module already uses the id
     */
    ModuleInfo register(Plugin owner, NibiruModule module);

    /** Disables and removes a module. Returns false if no module has that id. */
    boolean unregister(String id);

    /** Calls {@link NibiruModule#reload()} on one module. Returns its new state, or empty if unknown. */
    Optional<ModuleInfo> reload(String id);

    Optional<ModuleInfo> info(String id);

    /** The module instance, e.g. for module-to-module calls. */
    Optional<NibiruModule> get(String id);

    /** All registered modules, in registration order. */
    List<ModuleInfo> list();

    /**
     * {@code plugins/NibiruCore/modules/<id>/}, created if missing. Works before registration too.
     *
     * @throws IllegalArgumentException if the id is invalid
     */
    Path dataFolder(String id);
}
