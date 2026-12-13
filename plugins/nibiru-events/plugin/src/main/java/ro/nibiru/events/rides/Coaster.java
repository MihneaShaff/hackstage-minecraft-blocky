package ro.nibiru.events.rides;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.joml.Vector3f;
import ro.nibiru.events.util.Text;

/**
 * Roller coaster ({@code Fun.coaster}): a train of cars on ey's elliptic track (see {@link CoasterTrack}), two
 * riders per car. Chain lift with clatter, then the speed comes from the height. Riders board at the station
 * (t = 0 of the ellipse, east end); the train runs {@code laps} laps and stops back at the station.
 */
final class Coaster extends CycleRide {
    private static final String[] COLOURS = {"yellow", "blue", "red", "lime", "magenta", "cyan"};
    private final CoasterTrack track;
    private final int cars;
    private final double spacing, seatHeight;
    private final List<BlockDisplay> train = new ArrayList<>();
    private final List<Scene.Piece> carriages = new ArrayList<>();
    private long lastClatter = -1, lastHud = -1;
    private boolean windOn;

    Coaster(RidesService service, String id, ConfigurationSection cfg, Location anchor) {
        super(service, id, cfg, anchor);
        track = new CoasterTrack(cfg.getDouble("radius-x", 26), cfg.getDouble("radius-z", 11), cfg.getInt("laps", 2),
                cfg.getDouble("lift-speed", 3.5), cfg.getDouble("max-speed", 15), cfg.getDouble("min-speed", 3),
                cfg.getDouble("friction", .02), cfg.getDouble("brake", 4));
        cars = cfg.getInt("cars", 4);
        spacing = cfg.getDouble("spacing", 2);
        seatHeight = cfg.getDouble("seat-height", .55);
    }

    CoasterTrack track() {
        return track;
    }

    @Override
    List<String> models() {
        return List.of("rides_track_arc_0", "rides_track_arc_1", "rides_track_arc_2", "rides_track_arc_3",
                "rides_coaster_station", "rides_coaster_car_front", "rides_coaster_car");
    }

    @Override
    String misfit() {
        return changed(Map.of("radius-x", 26.0, "radius-z", 11.0, "seat-height", .55));
    }

    @Override
    void build() {
        for (int i = 0; i < 4; i++) scene.add("rides_track_arc_" + i, anchor, Pose.REST);
        scene.add("rides_coaster_station", anchor.clone().add(26, 0, 0), Pose.REST);
        carriages.clear();
        for (int i = 0; i < cars; i++)
            carriages.add(scene.add(i == 0 ? "rides_coaster_car_front" : "rides_coaster_car", anchor, Pose.REST));
        pose(0);
    }

    @Override
    void pose(double t) {
        for (int i = 0; i < cars; i++) {
            var p = car(i, t);
            carriages.get(i).move(place(p, 0, 0), Pose.onRail(p.yaw(), p.pitch()));
        }
    }

    @Override int capacity() { return cars * 2; }

    @Override double runSeconds() { return track.duration() + .5; }

    private CoasterTrack.Point car(int index, double t) {
        return track.point(track.distanceAt(t) - index * spacing);
    }

    private Location place(CoasterTrack.Point p, double up, double side) {
        double yaw = Math.toRadians(p.yaw());
        var at = anchor.clone().add(p.x() - Math.cos(yaw) * side, p.y() + up, p.z() - Math.sin(yaw) * side);
        at.setYaw((float) p.yaw());
        at.setPitch((float) p.pitch());
        return at;
    }

    @Override
    Location seatAt(int slot, double t) {
        var at = place(car(slot / 2, t), seatHeight, slot % 2 == 0 ? -.28 : .28);
        at.setPitch(0);
        return at;
    }

    @Override
    Seat seat(int slot, Location at) {
        return new Seat(at, null, new Vector3f(1), new Vector3f());
    }

    @Override
    String click(Player player, String button, Instant now) {
        String refused = super.click(player, button, now);
        if (refused == null && scene == null && train.isEmpty()) {
            for (int i = 0; i < cars; i++) {
                var body = Seat.spawn(place(car(i, 0), 0, 0), "minecraft:" + COLOURS[i % COLOURS.length] + "_concrete",
                        new Vector3f(1.1f, .5f, 1.6f), new Vector3f(-.55f, .05f, -.8f));
                train.add(body);
            }
            service.showProps(this);
        }
        return refused;
    }

    @Override
    void started() {
        lastClatter = lastHud = -1;
        windOn = false;
    }

    @Override
    void effects(double t, Instant now) {
        for (int i = 0; i < train.size(); i++) Seat.move(train.get(i), place(car(i, t), 0, 0));
        double distance = track.distanceAt(t);
        if (track.onLift(distance)) {
            long index = (long) Math.floor(t / .25);
            if (index != lastClatter) {
                lastClatter = index;
                for (Player p : service.audience(place(car(0, t), 0, 0), 20))
                    p.playSound(place(car(0, t), 0, 0),
                            "minecraft:block.chain.step", .7f, index % 2 == 0 ? .7f : .85f);
            }
            windOn = false;
        } else if (!windOn) {
            windOn = true;
            for (Player p : seats.keySet()) p.playSound(p.getLocation(), "minecraft:item.elytra.flying", .6f, 1.2f);
        }
        long second = (long) Math.floor(t * 2);
        if (second != lastHud) {
            lastHud = second;
            int lap = (int) Math.min(track.laps(), Math.floor(distance / track.length()) + 1);
            double speed = track.speed(distance) * 3.6;
            for (Player p : seats.keySet())
                p.sendActionBar(Text.mm("<gold>Tura " + lap + "/" + track.laps() + " • " + Math.round(speed)
                        + " km/h</gold> <gray>• SHIFT: cobori</gray>"));
        }
    }

    @Override
    void left(Player player) {
        super.left(player);
        player.stopSound("minecraft:item.elytra.flying");
    }

    @Override
    void finished() {
        train.forEach(BlockDisplay::remove);
        train.clear();
    }

    @Override
    Collection<Display> props() {
        var all = new ArrayList<>(super.props());
        all.addAll(train);
        return all;
    }

    @Override
    Location centre() {
        return anchor.clone().add(track.point(0).x(), 0, 0);
    }
}
