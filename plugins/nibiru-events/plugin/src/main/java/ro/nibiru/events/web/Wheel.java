package ro.nibiru.events.web;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import org.bukkit.configuration.ConfigurationSection;

/**
 * The prize wheel of wheel.yml: segments in drawing order, weighted draws with a daily stock per prize, voucher codes.
 * Pure, no Bukkit server needed, so the odds are testable. Docs: docs/PRIZE-WHEEL.md.
 */
public final class Wheel {
    public record Segment(String id, String shortLabel, String title, String description, String icon, String color,
                          int weight, boolean voucher, int points, int dailyStock) {}

    /** Code alphabet without look-alikes (no 0/O, 1/I/L). */
    private static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";

    private final List<Segment> segments;
    private final int cost, dailySpins, fallback;

    Wheel(List<Segment> segments, int cost, int dailySpins, String fallback) {
        if (segments.size() < 2) throw new IllegalArgumentException("roata are nevoie de cel putin 2 premii");
        if (segments.stream().mapToInt(Segment::weight).sum() <= 0) throw new IllegalArgumentException("suma sanselor e 0");
        this.segments = List.copyOf(segments);
        this.cost = Math.max(1, cost);
        this.dailySpins = Math.max(1, dailySpins);
        int f = -1;
        for (int i = 0; i < segments.size(); i++) if (segments.get(i).id().equals(fallback)) f = i;
        if (f < 0 || segments.get(f).dailyStock() > 0) throw new IllegalArgumentException("fallback lipsa sau cu stoc: " + fallback);
        this.fallback = f;
    }

    public static Wheel load(ConfigurationSection yaml) {
        List<Segment> list = new ArrayList<>();
        for (Map<?, ?> m : yaml.getMapList("segments")) {
            String id = str(m, "id", null);
            if (id == null || !id.matches("[a-z0-9_]{1,24}")) throw new IllegalArgumentException("id invalid: " + id);
            if (list.stream().anyMatch(s -> s.id().equals(id))) throw new IllegalArgumentException("id dublat: " + id);
            list.add(new Segment(id, str(m, "short", id.toUpperCase()), str(m, "title", id), str(m, "description", ""),
                    str(m, "icon", "star"), str(m, "color", "#8a3ffc"), num(m, "weight", 1),
                    Boolean.TRUE.equals(m.get("voucher")), num(m, "points", 0), num(m, "daily-stock", 0)));
        }
        return new Wheel(list, yaml.getInt("cost", 50), yaml.getInt("daily-spins", 5), yaml.getString("fallback", ""));
    }

    private static String str(Map<?, ?> m, String key, String def) {
        Object v = m.get(key);
        return v == null ? def : String.valueOf(v);
    }

    private static int num(Map<?, ?> m, String key, int def) {
        Object v = m.get(key);
        return v instanceof Number n ? Math.max(0, n.intValue()) : def;
    }

    public List<Segment> segments() { return segments; }
    public int cost() { return cost; }
    public int dailySpins() { return dailySpins; }

    /** Chance of a segment in percent, as shown on the site. */
    public double chance(int i) {
        int sum = segments.stream().mapToInt(Segment::weight).sum();
        return Math.round(segments.get(i).weight() * 10000.0 / sum) / 100.0;
    }

    /**
     * Draws a segment for {@code roll} in [0, 1). A prize whose daily stock is used up ({@code givenToday}) turns into the
     * fallback prize, so the odds shown never change mid-day.
     */
    public int draw(double roll, ToIntFunction<String> givenToday) {
        int sum = segments.stream().mapToInt(Segment::weight).sum();
        double at = roll * sum;
        int pick = segments.size() - 1;
        for (int i = 0; i < segments.size(); i++) {
            at -= segments.get(i).weight();
            if (at < 0) { pick = i; break; }
        }
        Segment s = segments.get(pick);
        if (s.dailyStock() > 0 && givenToday.applyAsInt(s.id()) >= s.dailyStock()) return fallback;
        return pick;
    }

    /** A voucher code: NBR-XXXX-XXXX, 40 bits of randomness. */
    public static String code(SecureRandom random) {
        StringBuilder sb = new StringBuilder("NBR-");
        for (int i = 0; i < 8; i++) {
            if (i == 4) sb.append('-');
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    /** The public wheel for the site (no weights, chances in percent). */
    public Map<String, Object> json(String unit) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < segments.size(); i++) {
            Segment s = segments.get(i);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.id());
            m.put("title", s.title());
            m.put("short", s.shortLabel());
            m.put("description", s.description());
            m.put("color", s.color());
            m.put("icon", s.icon());
            m.put("chance", chance(i));
            out.add(m);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cost", cost);
        m.put("dailySpins", dailySpins);
        m.put("unit", unit);
        m.put("segments", out);
        return m;
    }
}
