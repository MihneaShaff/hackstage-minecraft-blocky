package ro.nibiru.core.api;

import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.Optional;

/**
 * Static access to the NibiruCore API. The instance lives in the Bukkit {@code ServicesManager}, so this is just a
 * shortcut for {@code Bukkit.getServicesManager().load(NibiruCoreApi.class)}.
 *
 * <pre>{@code
 * NibiruCoreApi api = Nibiru.api();
 * api.modules().register(this, new MyModule());
 * }</pre>
 */
public final class Nibiru {

    private Nibiru() {
    }

    /**
     * The running API.
     *
     * @throws IllegalStateException if NibiruCore is not enabled (add {@code depend: [NibiruCore]} to plugin.yml)
     */
    public static NibiruCoreApi api() {
        return find().orElseThrow(() -> new IllegalStateException(
                "NibiruCore is not enabled. Add 'depend: [NibiruCore]' to your plugin.yml."));
    }

    /** The running API, or empty if NibiruCore is not enabled. */
    public static Optional<NibiruCoreApi> find() {
        RegisteredServiceProvider<NibiruCoreApi> reg = Bukkit.getServicesManager().getRegistration(NibiruCoreApi.class);
        return reg == null ? Optional.empty() : Optional.of(reg.getProvider());
    }
}
