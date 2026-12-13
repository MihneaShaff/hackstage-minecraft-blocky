package ro.nibiru.events.rides;

import java.util.Map;
import org.bukkit.Location;

/**
 * Where a ride stands in the generated resort, and its entrance arch (blocks from the anchor, front towards the yaw).
 * The swap lists hold world positions, so they are only valid while the anchor is still at {@code x 80 z}.
 */
record RideSite(double x, double z, double gateX, double gateZ, double gateYaw) {
    static final Map<String, RideSite> ALL = Map.of(
            "wheel", new RideSite(-159.5, -235.5, 0, -4, 180),
            "coaster", new RideSite(-204.5, -257.5, 31.5, 2, -90),
            "carousel", new RideSite(-203.5, -213.5, 0, -9.5, 180),
            "swing", new RideSite(-127.5, -225.5, 0, -8, 180),
            "drop", new RideSite(-225.5, -239.5, .5, -5.5, 180),
            "bumper", new RideSite(-185.5, -203.5, 0, -7, 180),
            "rink", new RideSite(-268.5, -71.5, 0, -18, 180));

    boolean at(Location anchor) {
        return Math.abs(anchor.getX() - x) < .01 && Math.abs(anchor.getY() - 80) < .01
                && Math.abs(anchor.getZ() - z) < .01;
    }
}
