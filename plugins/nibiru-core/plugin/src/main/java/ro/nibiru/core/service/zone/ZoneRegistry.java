package ro.nibiru.core.service.zone;

import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.zone.Cuboid;
import ro.nibiru.core.api.zone.Zone;
import ro.nibiru.core.service.YamlIO;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Pure zone storage and spatial lookup (no Bukkit). File format ({@code zones.yml}):
 * <pre>
 * zones:
 *   arena:
 *     name: Arena A - Beach, Please!
 *     world: world
 *     min: [-95, 60, 120]
 *     max: [95, 140, 350]
 *     tags: [stage]
 *     brand: beach-please
 *     priority: 0
 * </pre>
 */
public final class ZoneRegistry {

    /** Highest priority first, then smallest volume (most specific), then id. */
    public static final Comparator<Zone> ORDER = Comparator.comparingInt(Zone::priority).reversed()
            .thenComparingLong(z -> z.box().volume())
            .thenComparing(Zone::id);

    private final TreeMap<String, Zone> zones = new TreeMap<>();

    public synchronized Optional<Zone> get(String id) {
        return Optional.ofNullable(id == null ? null : zones.get(id));
    }

    public synchronized List<Zone> list() {
        return List.copyOf(zones.values());
    }

    public synchronized List<Zone> withTag(String tag) {
        return zones.values().stream().filter(z -> z.hasTag(tag)).toList();
    }

    public synchronized List<Zone> zonesAt(String world, int x, int y, int z) {
        List<Zone> out = new ArrayList<>();
        for (Zone zone : zones.values()) if (zone.contains(world, x, y, z)) out.add(zone);
        out.sort(ORDER);
        return out;
    }

    public synchronized Zone put(Zone zone) {
        zones.put(zone.id(), zone);
        return zone;
    }

    public synchronized Optional<Zone> remove(String id) {
        return Optional.ofNullable(zones.remove(id));
    }

    public synchronized void replaceAll(List<Zone> list) {
        zones.clear();
        list.forEach(z -> zones.put(z.id(), z));
    }

    public synchronized Map<String, Zone> snapshot() {
        return new LinkedHashMap<>(zones);
    }

    // --- codec ---

    public static Map<String, Object> encode(Iterable<Zone> list) {
        Map<String, Object> zones = new LinkedHashMap<>();
        for (Zone z : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", z.name());
            m.put("world", z.world());
            Cuboid b = z.box();
            m.put("min", List.of(b.minX(), b.minY(), b.minZ()));
            m.put("max", List.of(b.maxX(), b.maxY(), b.maxZ()));
            if (!z.tags().isEmpty()) m.put("tags", new ArrayList<>(z.tags()));
            if (z.brand() != null) m.put("brand", z.brand());
            if (z.priority() != 0) m.put("priority", z.priority());
            zones.put(z.id(), m);
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("zones", zones);
        return root;
    }

    public static List<Zone> decode(Map<String, Object> root, List<String> errors) {
        List<Zone> out = new ArrayList<>();
        YamlIO.map(root.get("zones")).forEach((id, value) -> {
            Map<String, Object> m = YamlIO.map(value);
            try {
                int[] min = triple(m.get("min"), "min");
                int[] max = triple(m.get("max"), "max");
                List<String> tags = new ArrayList<>();
                if (m.get("tags") instanceof List<?> l) l.forEach(t -> tags.add(String.valueOf(t)));
                Object brand = m.get("brand");
                out.add(new Zone(Ids.require(id, "zone"), YamlIO.str(m.get("name"), id), YamlIO.str(m.get("world"), null),
                        new Cuboid(min[0], min[1], min[2], max[0], max[1], max[2]), new java.util.HashSet<>(tags),
                        brand == null ? null : String.valueOf(brand), (int) YamlIO.num(m.get("priority"), 0)));
            } catch (IllegalArgumentException e) {
                errors.add("skipped zone '" + id + "': " + e.getMessage());
            }
        });
        return out;
    }

    private static int[] triple(Object o, String what) {
        if (o instanceof List<?> l && l.size() == 3) {
            int[] v = new int[3];
            for (int i = 0; i < 3; i++) {
                double d = YamlIO.num(l.get(i), Double.NaN);
                if (Double.isNaN(d)) throw new IllegalArgumentException(what + " must be [x, y, z] numbers");
                v[i] = (int) Math.floor(d);
            }
            return v;
        }
        throw new IllegalArgumentException(what + " must be [x, y, z]");
    }
}
