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
    /** A click target at the ride: the entrance, the rink's inside gate, the wheel's control desk. No label: null. */
    record Button(String id, Location at, float width, float height, String label) {}

    final RidesService service;
    final String id;
    final ConfigurationSection cfg;
    final Location anchor;
    final String name;
    final Map<Player, Seat> seats = new LinkedHashMap<>();
    boolean open;
    /** The ride's 3D models, or null while it runs on ey's blocks and the block displays. */
    Scene scene;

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

    /** True for a button that is not a way onto the ride: it also works while the ride is closed. */
    boolean control(String button) {
        return false;
    }

    /** {@code /ne rides start|stop}, for rides with an operator. */
    String start() {
        return "<red>" + name + " nu are panou de comanda; doar roata are.";
    }

    String halt() {
        return "<red>" + name + " nu are panou de comanda; foloseste /ne rides close " + id + ".";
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

    // ------------------------------------------------------------------ models (models/rides/README.md)

    /** Every model the ride needs; it only changes its look when BetterModel has all of them. */
    List<String> models() {
        return List.of();
    }

    /** Places the models at rest. Called with {@link #scene} set and nobody on the ride. */
    void build() {
    }

    /** The models were built for the default layout. Names the first setting in rides.yml that no longer matches. */
    String misfit() {
        return null;
    }

    final String changed(String key, double made) {
        return Math.abs(cfg.getDouble(key, made) - made) < 1e-6 ? null : key;
    }

    final String changed(Map<String, Double> made) {
        return made.entrySet().stream().map(e -> changed(e.getKey(), e.getValue()))
                .filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    /** Puts the models up. The entrance arch and its queue rails come with every ride. */
    void dress(RideModels source, RideSite site) {
        scene = new Scene(source);
        var gate = anchor.clone().add(site.gateX(), 0, site.gateZ());
        var pose = Pose.facing(site.gateYaw());
        scene.add("rides_arch_" + id, gate, pose);
        var lane = pose.apply(new org.joml.Vector3f(0, 0, -2));
        scene.add("rides_queue_rails", gate.clone().add(lane.x, 0, lane.z), pose);
        if (id.equals("wheel")) scene.add("rides_ticket_booth", anchor.clone().add(-19, 0, 10), Pose.REST);
        build();
    }

    /** New model items after BetterModel reloaded. */
    void refresh() {
        if (scene != null) scene.refresh();
    }

    void undress() {
        if (scene != null) scene.close();
        scene = null;
    }

    /** An invisible seat: the model around it is the visible part. */
    static Seat bare(Location at) {
        return new Seat(at, null, new org.joml.Vector3f(1), new org.joml.Vector3f());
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

    /** People in costume who belong to the ride; shown to the same audience. */
    Collection<org.bukkit.entity.Mannequin> people() {
        return List.of();
    }

    /** A left click of somebody who sits on this ride. */
    void swing(Player player) {
    }

    /** Centre used for the audience and the presence of the entrance. */
    Location centre() {
        return anchor;
    }

    static double seconds(Instant from, Instant now) {
        return from == null ? 0 : (now.toEpochMilli() - from.toEpochMilli()) / 1000.0;
    }
}
