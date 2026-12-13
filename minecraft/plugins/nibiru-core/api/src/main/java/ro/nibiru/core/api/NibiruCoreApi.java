package ro.nibiru.core.api;

import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.audience.Audiences;
import ro.nibiru.core.api.brand.BrandService;
import ro.nibiru.core.api.clock.WallClock;
import ro.nibiru.core.api.command.CommandService;
import ro.nibiru.core.api.data.PlayerDataService;
import ro.nibiru.core.api.module.ModuleRegistry;
import ro.nibiru.core.api.pack.ResourcePackService;
import ro.nibiru.core.api.point.PointService;
import ro.nibiru.core.api.telemetry.Telemetry;
import ro.nibiru.core.api.zone.ZoneService;

import java.nio.file.Path;

/**
 * Entry point to every shared NibiruCore service. Obtain it with {@link Nibiru#api()}; it is also handed to
 * {@link ro.nibiru.core.api.module.NibiruModule#enable(NibiruCoreApi)}.
 *
 * <p>Unless a method says otherwise, call it on the server main thread. {@link #telemetry()} and
 * {@link #playerData()} are safe from any thread.
 */
public interface NibiruCoreApi {

    /** API version implemented by the running core, e.g. {@code 1}. Bumped only on breaking changes. */
    int API_VERSION = 1;

    /** Version of the running NibiruCore plugin, e.g. {@code 0.4.1}. */
    String version();

    /** The NibiruCore plugin instance (for schedulers and logging context). */
    Plugin plugin();

    /** Module lifecycle: register, list, reload. */
    ModuleRegistry modules();

    /** Named points (location + yaw/pitch). {@code /wp} is built on this. */
    PointService points();

    /** Cuboid zones, zone membership and {@code ZoneEnterEvent}/{@code ZoneExitEvent}. */
    ZoneService zones();

    /** Brands shared by all modules (name, colour, optional logo glyph). */
    BrandService brands();

    /** Fire-and-forget analytics events, written asynchronously to daily JSONL files. */
    Telemetry telemetry();

    /** Per-player key/value data, namespaced per module, persisted by the core. */
    PlayerDataService playerData();

    /** The single server resource pack: module asset folders, sending on join. */
    ResourcePackService resourcePack();

    /** Subcommands under {@code /nebuniru}. */
    CommandService commands();

    /** Who should see an effect: zone audiences, nearby players, per-player particles and entities. */
    Audiences audiences();

    /** Wall-clock time and wall-clock scheduling (shows sync to {@link java.time.Instant}, not tick counts). */
    WallClock clock();

    /**
     * Data folder of a module: {@code plugins/NibiruCore/modules/<id>/}, created if missing.
     *
     * @throws IllegalArgumentException if the id is invalid
     */
    default Path moduleDataFolder(String moduleId) {
        return modules().dataFolder(moduleId);
    }
}
