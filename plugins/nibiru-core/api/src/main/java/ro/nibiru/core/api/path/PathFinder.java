package ro.nibiru.core.api.path;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Finds the way a guest would walk: around walls, fences, panes and barriers, up stairs, slabs and one-block steps,
 * through doors and gates a hand can open, down at most 3 blocks, never through water. It prefers wide paved paths over
 * grass.
 *
 * <p>The search runs off the main thread on a cached map of where one can stand, so a route across the whole resort does
 * not cost the server a tick. Call it on the main thread; the future also completes on the main thread, never with an
 * exception: look at {@link Route#status()}.
 *
 * <pre>{@code
 * PathFinder.find().ifPresent(paths -> paths.route(player.getLocation(), table).thenAccept(route -> {
 *     if (route.found() && player.isOnline()) show(player, route);
 * }));
 * }</pre>
 */
public interface PathFinder {

    /** The running implementation, or empty while NibiruCore is not enabled. */
    static Optional<PathFinder> find() {
        RegisteredServiceProvider<PathFinder> reg = Bukkit.getServicesManager().getRegistration(PathFinder.class);
        return reg == null ? Optional.empty() : Optional.of(reg.getProvider());
    }

    /** A route with {@link RouteOptions#DEFAULT}. */
    default CompletableFuture<Route> route(Location from, Location to) {
        return route(from, to, RouteOptions.DEFAULT);
    }

    /** Both places must be in the same world, else the answer is {@link Route.Status#NO_ROUTE}. */
    CompletableFuture<Route> route(Location from, Location to, RouteOptions options);

    /**
     * Tell the finder that blocks between these columns changed, after a paste or an overlay. Blocks that players place
     * and break are noticed by themselves; anything else is picked up within a few minutes.
     */
    void changed(World world, int x1, int z1, int x2, int z2);
}
