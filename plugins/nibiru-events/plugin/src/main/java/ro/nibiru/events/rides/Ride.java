package ro.nibiru.events.rides;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

/**
 * One ride of the Lunapark or the roller rink. Positions come from {@code rides.yml} as offsets [x, y, z] (east,
 * up, south, in blocks) from the ride's anchor in {@code zones.yml}. Docs: docs/RIDES.md.
 */
abstract class Ride {
    /** A click target at the ride: the entrance, or the rink's inside gate. */
    record Button(String id, Location at, float width, float height, String label) {}

    final RidesService service;
    final String id;
    final ConfigurationSection cfg;
    final Location anchor;
    final String name;
    final Map<Player, Seat> seats = new LinkedHashMap<>();
    boolean open;

    Ride(RidesService service, String id, ConfigurationSection cfg, Location anchor) {
        this.service = service;
        this.id = id;
        this.cfg = cfg;
        this.anchor = anchor;
        this.name = cfg.getString("name", id);
        this.open = cfg.getBoolean("open", true);
    }

    /** Anchor plus an offset read from the YAML list {@code key}, or the default. */
    Location at(String key, double x, double y, double z) {
        List<Double> list = cfg.getDoubleList(key);
        if (list.size() == 3) return anchor.clone().add(list.get(0), list.get(1), list.get(2));
        return anchor.clone().add(x, y, z);
    }

    Location exit() {
        return at("exit", 3, 0, -3);
    }

    List<Button> buttons() {
        return List.of(new Button("entrance", at("entrance", 0, 0, -3), 1.6f, 2f,
                "<gold><bold>" + name.toUpperCase() + "</bold></gold>\n<white>Click dreapta: urca"));
    }

    /** A click on one of the buttons. Returns null when boarded, otherwise the reason (action bar). */
    abstract String click(Player player, String button, Instant now);

    abstract void tick(Instant now, double dt);

    /** One-line state for {@code /ne rides status}. */
    abstract String state();

    boolean has(Player player) {
        return seats.containsKey(player);
    }

    int riders() {
        return seats.size();
    }

    /** Takes a player off the ride and puts them on the exit, safely. */
    void leave(Player player) {
        drop(player);
        service.land(player, exit());
    }

    /** Takes a player off the ride where they are (they were already moved away, e.g. teleported). */
    void drop(Player player) {
        Seat seat = seats.remove(player);
        if (seat != null) seat.remove();
        left(player);
    }

    /** Hook for ride state that depends on a rider (rink skates, bumper sessions). */
    void left(Player player) {
    }

    /** Everyone off, every entity removed. */
    void stop() {
        for (Player p : List.copyOf(seats.keySet())) leave(p);
    }

    /** Displays to show to the audience (seats, parts, decorations). */
    Collection<Display> props() {
        List<Display> all = new ArrayList<>();
        for (Seat seat : seats.values()) all.addAll(seat.entities());
        return all;
    }

    /** Centre used for the audience and the presence of the entrance. */
    Location centre() {
        return anchor;
    }

    static double seconds(Instant from, Instant now) {
        return from == null ? 0 : (now.toEpochMilli() - from.toEpochMilli()) / 1000.0;
    }
}
