package ro.nibiru.core.service.point;

import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.point.Point;
import ro.nibiru.core.service.YamlIO;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One-time import of the old {@code waypoints.yml} (NibiruCore ≤ 0.3) into the points registry. Old format:
 * <pre>
 * arena:
 *   location:
 *     ==: org.bukkit.Location
 *     world: world
 *     x: 0.5
 *     y: 81.0
 *     z: 60.5
 *     pitch: 10.0
 *     yaw: 180.0
 *   by: MihneaShaff
 * </pre>
 * Parsed as plain YAML (not Bukkit's Location deserialiser), so it works even if the world is not loaded yet.
 */
public final class WaypointMigration {

    /** @param points  converted points; @param skipped human-readable reasons for entries that were not imported */
    public record Result(List<Point> points, List<String> skipped) {
    }

    private WaypointMigration() {
    }

    /** Converts the parsed waypoints.yml root. Names are lower-cased; names that cannot become ids are skipped. */
    public static Result convert(Map<String, Object> root, Instant migratedAt) {
        List<Point> points = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        root.forEach((name, value) -> {
            String id = Ids.normalize(name).orElseGet(() -> Ids.slugify(name));
            if (!Ids.isValid(id)) {
                skipped.add(name + ": name cannot be used as an id");
                return;
            }
            if (!seen.add(id)) {
                skipped.add(name + ": duplicate of '" + id + "'");
                return;
            }
            Map<String, Object> entry = YamlIO.map(value);
            Map<String, Object> loc = YamlIO.map(entry.get("location"));
            if (loc.isEmpty()) {
                skipped.add(name + ": no location");
                return;
            }
            try {
                points.add(new Point(id, YamlIO.str(loc.get("world"), null),
                        YamlIO.num(loc.get("x"), Double.NaN), YamlIO.num(loc.get("y"), Double.NaN), YamlIO.num(loc.get("z"), Double.NaN),
                        (float) YamlIO.num(loc.get("yaw"), 0), (float) YamlIO.num(loc.get("pitch"), 0),
                        YamlIO.str(entry.get("by"), "?"), migratedAt));
            } catch (IllegalArgumentException e) {
                skipped.add(name + ": " + e.getMessage());
            }
        });
        return new Result(points, skipped);
    }

    /**
     * Imports {@code waypointsFile} into {@code registry} if it exists, then renames it to
     * {@code waypoints.yml.migrated} so it is not imported twice. Existing points with the same id win.
     *
     * @return the conversion result, or null if there was nothing to migrate
     */
    public static Result migrate(Path waypointsFile, PointRegistry registry) throws IOException {
        if (!Files.isRegularFile(waypointsFile)) return null;
        Result result = convert(YamlIO.read(waypointsFile), Instant.now());
        registry.putAll(result.points(), false);
        Files.move(waypointsFile, waypointsFile.resolveSibling(waypointsFile.getFileName() + ".migrated"),
                StandardCopyOption.REPLACE_EXISTING);
        return result;
    }
}
