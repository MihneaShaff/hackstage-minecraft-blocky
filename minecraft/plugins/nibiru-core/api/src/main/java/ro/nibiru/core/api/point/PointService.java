package ro.nibiru.core.api.point;

import org.bukkit.Location;

import java.util.List;
import java.util.Optional;

/**
 * The single registry of named points (stored in {@code plugins/NibiruCore/points.yml}). {@code /wp} reads and writes
 * the same registry, so a point a builder sets with {@code /wp set stage-left} is available to every module.
 * Main thread only.
 */
public interface PointService {

    Optional<Point> get(String id);

    /** The point's location, or empty if unknown or its world is not loaded. */
    default Optional<Location> location(String id) {
        return get(id).flatMap(Point::toLocation);
    }

    /**
     * Creates or replaces a point at {@code location} and saves.
     *
     * @throws IllegalArgumentException if the id is invalid or the location has no world
     */
    Point set(String id, Location location, String createdBy);

    /** Creates or replaces a point and saves. */
    Point put(Point point);

    /** Deletes and saves. False if there was no such point. */
    boolean delete(String id);

    /** All points, sorted by id. */
    List<Point> list();

    /** All points whose id starts with {@code prefix} (e.g. {@code "events-"}), sorted. */
    default List<Point> withPrefix(String prefix) {
        return list().stream().filter(p -> p.id().startsWith(prefix)).toList();
    }
}
