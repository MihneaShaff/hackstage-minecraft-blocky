package ro.nibiru.courier;

import org.bukkit.entity.TextDisplay;
import ro.nibiru.core.api.path.Route;
import ro.nibiru.courier.Config.Address;
import ro.nibiru.courier.Config.TourType;

import java.util.List;
import java.util.UUID;

/** One courier on one tour. Times are in game ticks of {@link Tours}. */
final class Job {

    final UUID player;
    final String name;
    final TourType tour;
    final List<Address> stops;
    final Pay pay;
    /** Ticks until the express clock runs out, or 0. */
    final long clock;
    long startedAt;

    int stop;
    int knocks;
    long legSince;
    double legMetres, metres;
    boolean greeted;

    /** The way to the next stop, or null while it is being looked up. */
    Route route;
    double at;
    long strayedAt, routedAt = -1000;
    boolean seeking, lost;

    long flewAt, awaySince, heldAt = -1000;
    double peak = Double.NEGATIVE_INFINITY;
    TextDisplay marker;

    Job(UUID player, String name, TourType tour, List<Address> stops, Pay pay, long clock, long now) {
        this.player = player;
        this.name = name;
        this.tour = tour;
        this.stops = List.copyOf(stops);
        this.pay = pay;
        this.clock = clock;
        this.startedAt = this.legSince = now;
    }

    Address next() {
        return stops.get(stop);
    }

    boolean away() {
        return awaySince > 0;
    }

    /** Metres still to walk to the next stop, or -1 while unknown. */
    double left() {
        return route == null ? -1 : Math.max(0, route.length() - at);
    }
}
