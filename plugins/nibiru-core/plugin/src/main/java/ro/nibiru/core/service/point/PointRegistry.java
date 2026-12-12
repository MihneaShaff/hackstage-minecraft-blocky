package ro.nibiru.core.service.point;

import org.bukkit.Location;
import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.point.Point;
import ro.nibiru.core.api.point.PointService;
import ro.nibiru.core.service.YamlIO;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Points persisted to {@code points.yml}:
 * <pre>
 * arena:
 *   world: world
 *   x: 0.5
 *   y: 81.0
 *   z: 60.5
 *   yaw: 180.0
 *   pitch: 10.0
 *   by: MihneaShaff
 *   updated: '2026-12-12T10:35:00Z'
 * </pre>
 */
public final class PointRegistry implements PointService {

    static final String HEADER = "# NibiruCore points: shared named locations (also what /wp lists). Ids: a-z 0-9 - _\n";

    private final Path file;
    private final Logger log;
    private final TreeMap<String, Point> points = new TreeMap<>();

    public PointRegistry(Path file, Logger log) {
        this.file = file;
        this.log = log;
    }

    public Path file() {
        return file;
    }

    /** Reloads from disk. Bad entries are logged and skipped. */
    public synchronized void load() {
        try {
            List<String> errors = new ArrayList<>();
            List<Point> loaded = decode(YamlIO.read(file), errors);
            points.clear();
            loaded.forEach(p -> points.put(p.id(), p));
            errors.forEach(e -> log.warning("points.yml: " + e));
        } catch (IOException | RuntimeException e) {
            log.log(Level.SEVERE, "Could not read " + file + "; keeping " + points.size() + " points in memory", e);
        }
    }

    public synchronized void save() {
        try {
            YamlIO.write(file, encode(points.values()), HEADER);
        } catch (IOException e) {
            log.log(Level.SEVERE, "Could not save " + file, e);
        }
    }

    @Override
    public synchronized Optional<Point> get(String id) {
        return Optional.ofNullable(id == null ? null : points.get(id));
    }

    @Override
    public Point set(String id, Location location, String createdBy) {
        return put(Point.of(id, location, createdBy));
    }

    @Override
    public synchronized Point put(Point point) {
        points.put(point.id(), point);
        save();
        return point;
    }

    /** Adds many points with a single save (migration). Existing ids are kept unless {@code overwrite}. */
    public synchronized int putAll(List<Point> list, boolean overwrite) {
        int n = 0;
        for (Point p : list) {
            if (!overwrite && points.containsKey(p.id())) continue;
            points.put(p.id(), p);
            n++;
        }
        if (n > 0) save();
        return n;
    }

    @Override
    public synchronized boolean delete(String id) {
        if (points.remove(id) == null) return false;
        save();
        return true;
    }

    @Override
    public synchronized List<Point> list() {
        return List.copyOf(points.values());
    }

    // --- codec (pure) ---

    static Map<String, Object> encode(Iterable<Point> list) {
        Map<String, Object> root = new LinkedHashMap<>();
        for (Point p : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("world", p.world());
            m.put("x", p.x());
            m.put("y", p.y());
            m.put("z", p.z());
            m.put("yaw", (double) p.yaw());
            m.put("pitch", (double) p.pitch());
            m.put("by", p.createdBy());
            m.put("updated", p.updatedAt().toString());
            root.put(p.id(), m);
        }
        return root;
    }

    static List<Point> decode(Map<String, Object> root, List<String> errors) {
        List<Point> out = new ArrayList<>();
        root.forEach((id, value) -> {
            Map<String, Object> m = YamlIO.map(value);
            try {
                Instant updated;
                try {
                    updated = Instant.parse(YamlIO.str(m.get("updated"), Instant.EPOCH.toString()));
                } catch (DateTimeParseException e) {
                    updated = Instant.EPOCH;
                }
                out.add(new Point(Ids.require(id, "point"), YamlIO.str(m.get("world"), null),
                        YamlIO.num(m.get("x"), Double.NaN), YamlIO.num(m.get("y"), Double.NaN), YamlIO.num(m.get("z"), Double.NaN),
                        (float) YamlIO.num(m.get("yaw"), 0), (float) YamlIO.num(m.get("pitch"), 0),
                        YamlIO.str(m.get("by"), "?"), updated));
            } catch (IllegalArgumentException e) {
                errors.add("skipped '" + id + "': " + e.getMessage());
            }
        });
        return out;
    }
}
