package ro.nibiru.courier;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** {@code courier.yml}, read once per reload. A mistake in one entry drops that entry and is listed in {@link #problems}. */
record Config(String world, String brand, String color, String trail, String trailLight, Depot depot, SecondGame second, Rules rules,
              Map<String, TourType> tours, Map<String, Address> addresses, List<String> problems) {

    record Spot(double x, double y, double z, float yaw) {
    }

    record Depot(Spot at, String name, String skin, String sign, List<String> talk) {
    }

    record SecondGame(String label, String command) {
    }

    record Rules(double deliverDistance, int tourMinutes, int reconnectMinutes, double walkSpeed, int comboMax, int bestSize) {
    }

    /** @param fragile knocks until the parcel breaks, 0 when it can't; @param clockSpeed metres per second, 0 without a clock */
    record TourType(String id, String name, String text, int parcels, double near, double far, int parcel, int finish, int tip,
                    int daily, String size, int fragile, double clockSpeed, double clockSpare) {
        boolean express() {
            return clockSpeed > 0;
        }

        /** The most this tour can pay. */
        int most(int comboMax) {
            int combo = 0;
            for (int i = 1; i < parcels; i++) combo += Math.min(comboMax, i);
            return parcels * (parcel + tip) + finish + combo;
        }
    }

    record Address(String id, String name, String place, Spot at, String skin, String call, String thanks, String late) {
    }

    static Config read(ConfigurationSection y) {
        List<String> problems = new ArrayList<>();
        ConfigurationSection d = y.getConfigurationSection("depot");
        if (d == null) throw new IllegalArgumentException("courier.yml: 'depot' is missing");
        Depot depot = new Depot(spot(d, "depot"), d.getString("name", "Dispecer"), d.getString("skin", "staff_2"),
                d.getString("sign", ""), List.copyOf(d.getStringList("talk")));
        ConfigurationSection s = y.getConfigurationSection("second-game");
        SecondGame second = s == null || s.getString("command", "").isBlank() ? null
                : new SecondGame(s.getString("label", "Alt joc"), s.getString("command"));
        Rules rules = new Rules(y.getDouble("rules.deliver-distance", 2.6), Math.max(1, y.getInt("rules.tour-minutes", 25)),
                Math.max(0, y.getInt("rules.reconnect-minutes", 5)), Math.max(1, y.getDouble("rules.walk-speed", 5)),
                Math.max(0, y.getInt("rules.combo-max", 3)), Math.max(1, y.getInt("rules.best-size", 5)));
        Map<String, TourType> tours = new LinkedHashMap<>();
        each(y, "tours", problems, (id, t) -> tours.put(id, new TourType(id, text(t, "name"), t.getString("text", ""),
                Math.clamp(t.getInt("parcels", 1), 1, 9), t.getDouble("near", 40), t.getDouble("far", 200), t.getInt("parcel", 4),
                t.getInt("finish", 2), t.getInt("tip", 2), t.getInt("daily", 3), t.getString("size", "small"), t.getInt("fragile", 0),
                t.getBoolean("express") ? Math.max(1, t.getDouble("clock-speed", 4)) : 0, t.getDouble("clock-spare", 10))));
        Map<String, Address> addresses = new LinkedHashMap<>();
        each(y, "addresses", problems, (id, a) -> addresses.put(id, new Address(id, text(a, "name"), text(a, "place"),
                spot(a, id), a.getString("skin", "teen_1"), a.getString("wait", ""), text(a, "thanks"), a.getString("late", a.getString("thanks")))));
        if (tours.isEmpty()) problems.add("no tours");
        int longest = tours.values().stream().mapToInt(TourType::parcels).max().orElse(0);
        if (addresses.size() <= longest) problems.add("only " + addresses.size() + " addresses for a tour of " + longest);
        return new Config(y.getString("world", "world"), y.getString("brand.name", "eMagie"), y.getString("brand.color", "#ffa25e"),
                y.getString("brand.trail", "#ff7a1a"), y.getString("brand.trail-light", "#ffe14a"),
                depot, second, rules, tours, addresses, problems);
    }

    private interface Entry {
        void read(String id, ConfigurationSection section);
    }

    private static void each(ConfigurationSection y, String key, List<String> problems, Entry entry) {
        ConfigurationSection root = y.getConfigurationSection(key);
        if (root == null) return;
        for (String id : root.getKeys(false)) {
            try {
                ConfigurationSection s = root.getConfigurationSection(id);
                if (s == null) throw new IllegalArgumentException("not a section");
                if (!id.matches("[a-z0-9_]{1,32}")) throw new IllegalArgumentException("ids are a-z 0-9 _");
                entry.read(id, s);
            } catch (RuntimeException e) {
                problems.add(key + "." + id + ": " + e.getMessage());
            }
        }
    }

    private static String text(ConfigurationSection s, String key) {
        String v = s.getString(key, "");
        if (v.isBlank()) throw new IllegalArgumentException("'" + key + "' is missing");
        return v;
    }

    static Spot spot(ConfigurationSection s, String what) {
        List<Double> v = s.getDoubleList("at");
        if (v.size() < 3) throw new IllegalArgumentException(what + ": 'at' must be [x, y, z, yaw]");
        return new Spot(v.get(0), v.get(1), v.get(2), v.size() > 3 ? v.get(3).floatValue() : 0);
    }
}
