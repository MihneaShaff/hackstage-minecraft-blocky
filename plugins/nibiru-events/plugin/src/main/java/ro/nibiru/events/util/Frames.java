package ro.nibiru.events.util;

import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.util.Vector;

/**
 * The anchor frame used across the module: an anchor's yaw is "forward"; offsets are {@code [right, up, forward]}
 * as seen by someone standing on the anchor and looking forward (same convention as fixtures.yml).
 */
public final class Frames {

    private Frames() {
    }

    public static Vector forward(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vector(-Math.sin(r), 0, Math.cos(r));
    }

    public static Vector right(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vector(-Math.cos(r), 0, -Math.sin(r));
    }

    /** The anchor moved by {@code [right, up, forward]} in its own frame; keeps the anchor's yaw and pitch. */
    public static Location offset(Location anchor, double right, double up, double forward) {
        Vector f = forward(anchor.getYaw());
        Vector r = right(anchor.getYaw());
        return anchor.clone().add(r.multiply(right)).add(0, up, 0).add(f.multiply(forward));
    }

    public static Location offset(Location anchor, double[] offset) {
        if (offset == null || offset.length < 3) {
            return anchor.clone();
        }
        return offset(anchor, offset[0], offset[1], offset[2]);
    }

    /** {@code from} turned to look at {@code target}. */
    public static Location lookingAt(Location from, Location target) {
        Location result = from.clone();
        Vector dir = target.toVector().subtract(from.toVector());
        if (dir.lengthSquared() > 1.0E-6) {
            result.setDirection(dir);
        }
        return result;
    }

    /** The horizontal block face closest to a yaw (yaw 180 = north). */
    public static BlockFace face(float yaw) {
        int quarter = Math.floorMod(Math.round(yaw / 90f), 4);
        return switch (quarter) {
            case 0 -> BlockFace.SOUTH;
            case 1 -> BlockFace.WEST;
            case 2 -> BlockFace.NORTH;
            default -> BlockFace.EAST;
        };
    }
}
