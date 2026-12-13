package ro.nibiru.events.rides;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Chair swing ride ({@code Fun.swingRide}): 12 chairs hang from the rotating top (pivots at radius 4, 13 blocks up)
 * on 7.3-block chains, resting where ey's block chairs are (radius 6, seat top at anchor + 6). As the top spins up
 * the chairs fly outward and up: tan(tilt) = omega^2 R / g.
 */
final class SwingRide extends SpinRide {
    private final int count;
    private final double pivot, top, chain, rest;
    private Scene.Piece crown;
    private final List<Scene.Piece> chairs = new ArrayList<>();

    SwingRide(RidesService service, String id, ConfigurationSection cfg, Location anchor) {
        super(service, id, cfg, anchor, 1, 8);
        count = cfg.getInt("seats", 12);
        pivot = cfg.getDouble("pivot-radius", 4);
        top = cfg.getDouble("pivot-height", 13);
        double restRadius = cfg.getDouble("rest-radius", 6), restHeight = cfg.getDouble("rest-height", 6);
        chain = Math.hypot(restRadius - pivot, top - restHeight);
        rest = Math.asin((restRadius - pivot) / chain);
    }

    @Override int capacity() { return count; }

    private double angle(int slot, double t) {
        return slot * 2 * Math.PI / count + spin(t);
    }

    private double tilt(double t) {
        return RideMath.swingTilt(speed(t), pivot, chain, rest);
    }

    @Override
    Location seatAt(int slot, double t) {
        double a = angle(slot, t), phi = tilt(t);
        double r = pivot + chain * Math.sin(phi);
        var at = anchor.clone().add(Math.cos(a) * r, top - chain * Math.cos(phi) + .05, Math.sin(a) * r);
        at.setYaw(0);
        at.setPitch(0);
        return at;
    }

    @Override
    List<String> models() {
        return List.of("rides_swing_top", "rides_swing_chair");
    }

    @Override
    String misfit() {
        return changed(Map.of("pivot-radius", 4.0, "pivot-height", 13.0, "rest-radius", 6.0, "rest-height", 6.0));
    }

    @Override
    void build() {
        crown = scene.add("rides_swing_top", anchor, Pose.REST);
        chairs.clear();
        for (int i = 0; i < count; i++) chairs.add(scene.add("rides_swing_chair", pivotAt(i, 0), Pose.REST));
        pose(0);
    }

    @Override
    void pose(double t) {
        crown.move(anchor, Pose.spin(-spin(t)));
        double phi = tilt(t);
        for (int i = 0; i < count; i++)
            chairs.get(i).move(pivotAt(i, t), Pose.of(new Quaternionf().rotationY((float) (Math.PI - angle(i, t)))
                    .rotateZ((float) -phi)));
    }

    @Override
    float heading(int slot) {
        return (float) Math.toDegrees(angle(slot, 0));
    }

    private Location pivotAt(int slot, double t) {
        double a = angle(slot, t);
        return anchor.clone().add(Math.cos(a) * pivot, top, Math.sin(a) * pivot);
    }

    @Override
    Seat seat(int slot, Location at) {
        var seat = new Seat(at, slot % 2 == 0 ? "minecraft:cyan_concrete" : "minecraft:yellow_concrete",
                new Vector3f(.8f, .15f, .8f), new Vector3f(-.4f, -.2f, -.4f));
        seat.part(pivotAt(slot, 0), "minecraft:iron_chain[axis=y]", new Vector3f(1, (float) chain, 1), new Vector3f());
        parts(seat, slot, 0, at);
        return seat;
    }

    @Override
    void parts(Seat seat, int slot, double t, Location at) {
        var from = pivotAt(slot, t);
        var down = new Vector3f((float) (at.getX() - from.getX()), (float) (at.getY() - from.getY()),
                (float) (at.getZ() - from.getZ()));
        // Chair tilted with the chain: its up axis points back along the chain to the pivot.
        var rotation = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f(down).negate().normalize());
        var scale = new Vector3f(.8f, .15f, .8f);
        seat.mount.setInterpolationDelay(0);
        seat.mount.setTransformation(new Transformation(rotation.transform(new Vector3f(-.4f, -.2f, -.4f)),
                rotation, scale, new Quaternionf()));
        for (var part : seat.parts) {
            Seat.move(part, from);
            Seat.beam(part, down, (float) chain, 1);
        }
    }

    @Override
    void effects(double t, Instant now) {
        long index = (long) Math.floor(t / 2);
        if (index == lastCreak) return;
        lastCreak = index;
        double speed = speed(t) / omega;
        for (Player p : seats.keySet()) {
            // One wind loop per ride, started once the chairs fly out (stopped when the rider leaves).
            if (index == 2) p.playSound(p.getLocation(), "minecraft:item.elytra.flying", .35f, 1.2f);
            p.playSound(p.getLocation(), "minecraft:block.chain.step", (float) (.2 + .3 * speed), .8f);
        }
    }

    private long lastCreak = -1;

    @Override
    void started() {
        lastCreak = -1;
    }

    @Override
    void left(Player player) {
        super.left(player);
        player.stopSound("minecraft:item.elytra.flying");
    }
}
