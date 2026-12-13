package ro.nibiru.events.sponsor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import ro.nibiru.events.util.Durations;

/** {@code programme/moments.yml}. Format: docs/PROGRAMME.md. */
record MomentSpec(boolean enabled, int everyTicks, int minPlayers, Host host, Map<String, Moment> moments) {

    static final Set<String> MECHANICS = Set.of("rain", "cannon", "photo");
    static final Set<String> POSES = Set.of("jump", "sneak", "wave");

    record Host(String name, String model, String skin, String color, double[] enter, double[] mark) {
    }

    /**
     * @param fall      blocks a second (rain)
     * @param perSecond things that start falling every second for one or two players (rain)
     * @param flight    ticks from the host's hands to the ground (cannon)
     * @param shotEvery ticks between shots (cannon)
     * @param shots     poses of the photo: jump, sneak, wave
     * @param each      points for one catch or one photo
     * @param most      points one player can get from this moment
     */
    record Moment(String id, String brand, String mechanic, String title, String tagline, String call, int length, List<String> items, double size,
                  double fall, double perSecond, int flight, int shotEvery, List<String> shots, int each, int most, List<String> slides,
                  List<String> hello, List<String> bye) {

        int points(int catches) {
            return Math.min(most, catches * each);
        }
    }

    static MomentSpec parse(ConfigurationSection yaml) {
        ConfigurationSection s = yaml.getConfigurationSection("settings");
        if (s == null) s = yaml.createSection("settings");
        ConfigurationSection h = s.getConfigurationSection("host");
        if (h == null) h = s.createSection("host");
        Host host = new Host(h.getString("name", "Gazda"), h.getString("model", ""), h.getString("skin", "staff_1"), h.getString("color", "#ff5fb0"),
                vector(h, "enter", new double[]{11, 0, -12}), vector(h, "mark", new double[]{5, 0, -2.5}));
        Map<String, Moment> moments = new LinkedHashMap<>();
        ConfigurationSection all = yaml.getConfigurationSection("moments");
        if (all != null) for (String id : all.getKeys(false)) moments.put(id, moment(id, all.getConfigurationSection(id)));
        return new MomentSpec(s.getBoolean("enabled", true), ticks(s, "every", 0), Math.max(1, s.getInt("min-players", 1)), host, moments);
    }

    private static Moment moment(String id, ConfigurationSection m) {
        String mechanic = m.getString("mechanic", "");
        if (!MECHANICS.contains(mechanic)) throw new IllegalArgumentException("momentul '" + id + "': mechanic trebuie sa fie unul din " + MECHANICS);
        if (!m.isString("brand")) throw new IllegalArgumentException("momentul '" + id + "' nu are 'brand'");
        List<String> shots = m.getStringList("shots");
        if (!POSES.containsAll(shots)) throw new IllegalArgumentException("momentul '" + id + "': shots poate avea doar " + POSES);
        if (shots.isEmpty()) shots = List.of("jump", "sneak", "wave");
        // A whole moment stays between 20 and 40 seconds: about 12 of them are the host talking.
        int length = mechanic.equals("photo") ? shots.size() * Photo.ROUND : Math.clamp(ticks(m, "length", 20 * 20), 160, 28 * 20);
        return new Moment(id, m.getString("brand"), mechanic, m.getString("title", id), m.getString("tagline", ""), m.getString("call", ""), length,
                m.getStringList("items"), m.getDouble("size", 1), Math.clamp(m.getDouble("fall", 3), 1, 10), Math.clamp(m.getDouble("per-second", 5), 0.5, 10),
                Math.clamp(ticks(m, "flight", 40), 15, 80), Math.max(10, ticks(m, "shot-every", 30)), shots, Math.max(0, m.getInt("points-each", 1)),
                Math.max(0, m.getInt("most", 15)), m.getStringList("slides"), m.getStringList("hello"), m.getStringList("bye"));
    }

    private static int ticks(ConfigurationSection s, String key, int fallback) {
        return s.contains(key) ? Durations.toTicks(s.get(key)) : fallback;
    }

    private static double[] vector(ConfigurationSection s, String key, double[] fallback) {
        List<Double> raw = new ArrayList<>(s.getDoubleList(key));
        return raw.size() == 3 ? raw.stream().mapToDouble(Double::doubleValue).toArray() : fallback;
    }
}
