package ro.nibiru.events.rides;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ro.nibiru.events.util.Text;

/**
 * Ferris wheel ({@code Fun.ferrisWheel}): 20 gondolas on a 19-block radius around the hub 22.5 blocks above the
 * anchor, in the X-Y plane. The wheel turns one gondola per step: a dwell (boarding at the bottom) and an eased
 * move, so a full turn takes gondolas x (dwell + move) seconds. A rider boards the gondola at the bottom and is
 * set down when it comes back after a full turn. The wheel only turns while someone rides; it stops at a dwell.
 */
final class FerrisWheel extends Ride {
    private static final String[] CABINS = {"magenta", "purple", "cyan", "yellow", "pink"};
    private static final String[] GONDOLAS = {"rides_wheel_gondola", "rides_wheel_gondola_gold", "rides_wheel_gondola_ice",
            "rides_wheel_gondola_violet"};

    private record Rider(int gondola, long boarded, int place) {}

    private final RideMath.Wheel wheel;
    private final Location hub;
    private final double radius, hang;
    private final int places;
    private final Map<Player, Rider> riders = new HashMap<>();
    private final Map<Integer, BlockDisplay> cabins = new HashMap<>();
    private final Map<Player, Boolean> sawTop = new HashMap<>();
    /** Whole steps done before the current run; the wheel position is base + wheel.steps(run time). */
    private long base;
    private Instant running;
    private long lastStep = -1;
    private Scene.Piece rim;
    private final List<Scene.Piece> gondolas = new ArrayList<>();

    FerrisWheel(RidesService service, String id, ConfigurationSection cfg, Location anchor) {
        super(service, id, cfg, anchor);
        wheel = new RideMath.Wheel(cfg.getInt("gondolas", 20), cfg.getDouble("dwell", 2), cfg.getDouble("move", 2.5));
        hub = at("hub", 0, 22.5, 0);
        radius = cfg.getDouble("radius", 19);
        hang = cfg.getDouble("hang", 1.4);
        places = Math.max(1, cfg.getInt("seats-per-gondola", 2));
    }

    @Override
    List<String> models() {
        var all = new ArrayList<>(List.of(GONDOLAS));
        all.addAll(List.of("rides_wheel_base", "rides_wheel_rim", "rides_ticket_booth"));
        return all;
    }

    @Override
    String misfit() {
        return changed(Map.of("gondolas", 20.0, "seats-per-gondola", 2.0, "radius", 19.0, "hang", 1.4));
    }

    @Override
    void build() {
        scene.add("rides_wheel_base", anchor, Pose.REST);
        rim = scene.add("rides_wheel_rim", hub, Pose.REST);
        gondolas.clear();
        for (int i = 0; i < wheel.gondolas(); i++)
            gondolas.add(scene.add(GONDOLAS[i % GONDOLAS.length], hub, Pose.REST));
        pose(base);
    }

    /** The rim turns with the gondolas; the gondolas hang straight from it. */
    private void pose(double steps) {
        rim.move(hub, Pose.of(new Quaternionf().rotationZ((float) (wheel.angle(0, steps) - 1.5 * Math.PI))));
        for (int i = 0; i < wheel.gondolas(); i++) {
            double a = wheel.angle(i, steps);
            gondolas.get(i).move(hub.clone().add(Math.cos(a) * radius, Math.sin(a) * radius, 0), Pose.REST);
        }
    }

    private double runTime(Instant now) {
        return running == null ? 0 : seconds(running, now);
    }

    private double steps(Instant now) {
        return base + (running == null ? 0 : wheel.steps(runTime(now)));
    }

    private boolean dwelling(Instant now) {
        return running == null || wheel.dwelling(runTime(now));
    }

    private Location seatAt(int gondola, int place, double steps) {
        double a = wheel.angle(gondola, steps);
        double side = places == 1 ? 0 : (place - (places - 1) / 2.0) * .6;
        var at = hub.clone().add(Math.cos(a) * radius, Math.sin(a) * radius - hang, side);
        at.setYaw(-90);
        return at;
    }

    @Override
    String click(Player player, String button, Instant now) {
        if (!dwelling(now)) {
            long wait = Math.max(1, Math.round(wheel.untilDwell(runTime(now))));
            return "Roata se misca. Urci la urmatoarea oprire, in " + wait + "s.";
        }
        long step = Math.round(steps(now));
        int gondola = wheel.bottom(step);
        int place = 0;
        while (place < places) {
            final int p = place;
            if (riders.values().stream().noneMatch(r -> r.gondola() == gondola && r.place() == p)) break;
            place++;
        }
        if (place >= places) return "Cabina e plina. Asteapta urmatoarea.";
        var seat = new Seat(seatAt(gondola, place, step), null, new Vector3f(1), new Vector3f());
        if (!seat.mount(service, player)) {
            seat.remove();
            return "Nu te-am putut aseza. Mai incearca o data.";
        }
        if (scene != null) player.setRotation(-90, 0);
        seats.put(player, seat);
        riders.put(player, new Rider(gondola, step, place));
        if (scene == null) cabins.computeIfAbsent(gondola, g -> Seat.spawn(cabin(g, step),
                "minecraft:" + CABINS[g % CABINS.length] + "_stained_glass",
                new Vector3f(1.3f, 1.9f, .6f * places + .5f), new Vector3f(-.65f, -.75f, -(.6f * places + .5f) / 2)));
        service.showProps(this);
        if (running == null) running = now;
        player.sendActionBar(Text.mm("<aqua>O tura completa, cam " + Math.round(wheel.turn())
                + "s • SHIFT: cobori</aqua>"));
        return null;
    }

    @Override
    void tick(Instant now, double dt) {
        for (var entry : List.copyOf(seats.entrySet()))
            if (!entry.getValue().seated()) service.leaveLater(this, entry.getKey());
        if (running == null) return;
        double steps = steps(now);
        boolean dwell = dwelling(now);
        long whole = Math.round(steps);
        if (scene != null) pose(steps);
        if (dwell && whole != lastStep) {
            lastStep = whole;
            // A full turn: set down everyone whose gondola is back at the bottom.
            for (var entry : List.copyOf(riders.entrySet())) {
                if (whole - entry.getValue().boarded() >= wheel.gondolas()) {
                    Player p = entry.getKey();
                    leave(p);
                    p.sendActionBar(Text.mm("<green>Multumim pentru tura! Revino diseara, cu luminile aprinse.</green>"));
                }
            }
            if (riders.isEmpty()) {
                base = whole;
                running = null;
                return;
            }
            for (Player p : seats.keySet()) p.playSound(p.getLocation(), "minecraft:block.chain.place", .3f, .7f);
        }
        for (var entry : riders.entrySet()) {
            Rider r = entry.getValue();
            Seat seat = seats.get(entry.getKey());
            if (seat == null) continue;
            seat.move(seatAt(r.gondola(), r.place(), steps));
            double a = wheel.angle(r.gondola(), steps);
            double top = Math.sin(a);
            if (top > .97 && !sawTop.getOrDefault(entry.getKey(), false)) {
                sawTop.put(entry.getKey(), true);
                entry.getKey().sendActionBar(Text.mm("<light_purple>Esti in varful roti, la "
                        + Math.round(hub.getY() + radius - anchor.getY()) + " m. Toata statiunea e la picioarele tale!</light_purple>"));
            }
        }
        for (var entry : cabins.entrySet()) Seat.move(entry.getValue(), cabin(entry.getKey(), steps));
    }

    /** The cabin is centred on the gondola (between its places), facing south. */
    private Location cabin(int gondola, double steps) {
        var at = seatAt(gondola, 0, steps).add(0, 0, places == 1 ? 0 : .3 * (places - 1));
        at.setYaw(0);
        return at;
    }

    @Override
    void left(Player player) {
        Rider r = riders.remove(player);
        sawTop.remove(player);
        if (r != null && riders.values().stream().noneMatch(o -> o.gondola() == r.gondola())) {
            var cabin = cabins.remove(r.gondola());
            if (cabin != null) cabin.remove();
        }
    }

    @Override
    void stop() {
        super.stop();
        cabins.values().forEach(BlockDisplay::remove);
        cabins.clear();
        running = null;
        if (scene != null) pose(base);
    }

    @Override
    Collection<Display> props() {
        var all = new ArrayList<>(super.props());
        all.addAll(cabins.values());
        return all;
    }

    @Override
    String state() {
        if (running == null) return "oprita, " + riders.size() + " pasageri";
        return "se invarte, " + riders.size() + " pasageri";
    }
}
