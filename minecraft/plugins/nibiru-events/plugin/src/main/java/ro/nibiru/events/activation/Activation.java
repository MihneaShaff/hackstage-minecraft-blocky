package ro.nibiru.events.activation;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import ro.nibiru.events.util.Durations;

/**
 * One brand activation from {@code activations.yml}: a mini-game at a stand, paid in points.
 *
 * @param type       clicker, reaction, memory, safe or catch (docs/ACTIVATIONS.md)
 * @param points     points for a perfect result; the game scales it by the score
 * @param cooldown   time between two paid plays of the same player
 * @param dailyLimit paid plays per player per day (players can keep playing for fun)
 * @param params     everything else, read by the game
 */
public record Activation(
        String id,
        String type,
        String name,
        String brand,
        String anchor,
        double[] offset,
        int points,
        Duration cooldown,
        int dailyLimit,
        String prop,
        List<String> howTo,
        Map<String, Object> params) {

    public static Activation parse(String id, ConfigurationSection s) {
        if (s == null) {
            throw new IllegalArgumentException("fara setari");
        }
        String type = s.getString("type");
        if (type == null) {
            throw new IllegalArgumentException("lipseste 'type'");
        }
        String anchor = s.getString("anchor");
        if (anchor == null) {
            throw new IllegalArgumentException("lipseste 'anchor'");
        }
        List<Double> off = s.getDoubleList("offset");
        Map<String, Object> params = new LinkedHashMap<>();
        for (String key : s.getKeys(false)) {
            if (!List.of("type", "name", "brand", "anchor", "offset", "points", "cooldown", "daily-limit", "prop", "how-to")
                    .contains(key)) {
                params.put(key, s.get(key));
            }
        }
        return new Activation(id, type, s.getString("name", id), s.getString("brand", ""), anchor,
                off.size() == 3 ? new double[]{off.get(0), off.get(1), off.get(2)} : new double[3],
                Math.max(0, s.getInt("points", 20)),
                Durations.toDuration(s.getString("cooldown", "10m")),
                Math.max(0, s.getInt("daily-limit", 3)),
                s.getString("prop", ""),
                s.getStringList("how-to"),
                Map.copyOf(params));
    }

    public int integer(String key, int fallback) {
        Object v = params.get(key);
        return v instanceof Number n ? n.intValue() : fallback;
    }

    public double seconds(String key, double fallback) {
        Object v = params.get(key);
        if (v == null) {
            return fallback;
        }
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        return Durations.toDuration(String.valueOf(v)).toMillis() / 1000.0;
    }

    public String string(String key, String fallback) {
        Object v = params.get(key);
        return v == null ? fallback : String.valueOf(v);
    }

    @SuppressWarnings("unchecked")
    public List<String> strings(String key) {
        Object v = params.get(key);
        if (v instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    @SuppressWarnings("unchecked")
    public List<double[]> offsets(String key) {
        Object v = params.get(key);
        if (!(v instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().filter(e -> e instanceof List<?>).map(e -> {
            List<?> l = (List<?>) e;
            double[] out = new double[3];
            for (int i = 0; i < Math.min(3, l.size()); i++) {
                out[i] = ((Number) l.get(i)).doubleValue();
            }
            return out;
        }).toList();
    }

    /** Points for a score between 0 and 1, rounded; at least 1 point for any non-zero score. */
    public int pointsFor(double score) {
        double clamped = Math.max(0, Math.min(1, score));
        if (clamped == 0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(points * clamped));
    }
}
