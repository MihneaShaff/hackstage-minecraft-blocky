package ro.nibiru.core.api.point;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import ro.nibiru.core.api.Ids;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * A named point: world + position + facing. Stored by world name, so a point survives the world being unloaded.
 *
 * @param id        stable id ({@link Ids})
 * @param world     world name
 * @param createdBy who set it (player name, module id or "console")
 * @param updatedAt when it was last set
 */
public record Point(String id, String world, double x, double y, double z, float yaw, float pitch,
                    String createdBy, Instant updatedAt) {

    public Point {
        Ids.require(id, "point");
        if (world == null || world.isBlank()) throw new IllegalArgumentException("Point " + id + " has no world");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Point " + id + " has a non-finite coordinate");
        }
        createdBy = createdBy == null || createdBy.isBlank() ? "?" : createdBy;
        updatedAt = Objects.requireNonNullElse(updatedAt, Instant.EPOCH);
    }

    /** A point at {@code location} (which must have a world), set now. */
    public static Point of(String id, Location location, String createdBy) {
        World world = Objects.requireNonNull(location.getWorld(), "location has no world");
        return new Point(id, world.getName(), location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch(), createdBy, Instant.now());
    }

    /** The location, or empty if the world is not loaded. */
    public Optional<Location> toLocation() {
        World w = Bukkit.getWorld(world);
        return w == null ? Optional.empty() : Optional.of(new Location(w, x, y, z, yaw, pitch));
    }

    public int blockX() {
        return (int) Math.floor(x);
    }

    public int blockY() {
        return (int) Math.floor(y);
    }

    public int blockZ() {
        return (int) Math.floor(z);
    }
}
