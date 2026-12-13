package ro.nibiru.events.programme;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;

/** {@code programme/programme.yml}: the stages of the programme and how every act behaves on them. Format: docs/PROGRAMME.md. */
public record ProgrammeSpec(Map<String, Stage> stages, Map<String, Act> acts, Act fallback, int awakeRadius) {

    /** A model that always stands at a stage. */
    public record Piece(String model, double[] offset, float yaw) {
    }

    /** Free floor for the crowd, {@code [right from, right to, forward from, forward to]}. */
    public record Block(double right0, double right1, double forward0, double forward1) {
    }

    /** One step of a calm look: the same keys as a fixture cue. */
    public record Light(List<String> targets, String action, Map<String, Object> params) {
    }

    /**
     * @param marks where the artist goes, by section kind: {@code front} always exists; offsets from the anchor
     * @param enter way in from backstage, the first point is where the artist appears
     * @param zone  players of this zone are the audience; empty = players within {@code radius}
     * @param speaker anchor the music comes from, audible {@code 16 * volume} blocks around it
     * @param rig   what the parts of an act's show (heads, wash, sparks, ice, fire, paper, flash) are on this stage
     * @param dark  what goes out at the end of a song: everything in {@code rig} unless the file says otherwise
     */
    public record Stage(String id, String name, String anchor, String zone, double radius, double scale, boolean main, List<double[]> enter,
                 Map<String, double[]> marks, double[] sign, List<String> screens, String speaker, double volume,
                 Map<String, List<String>> rig, List<String> dark, List<Piece> kit,
                 int fans, List<Block> crowd, double crowdUp, List<List<Light>> calm) {

        public double[] mark(String id) {
            return marks.getOrDefault(id, marks.get("front"));
        }
    }

    public record Act(String id, String name, String model, String skin, String color, String accent, boolean dj, List<String> shows, String encore,
               String picture, String hold, List<String> hello, List<String> talk, List<String> bye) {
    }

    Act act(String id, String title) {
        Act act = acts.get(id);
        if (act != null) return title == null || title.isBlank() ? act : withName(act, title);
        return new Act(id, title == null || title.isBlank() ? id : title, fallback.model, fallback.skin, fallback.color, fallback.accent, fallback.dj,
                fallback.shows, fallback.encore, fallback.picture, fallback.hold, fallback.hello, fallback.talk, fallback.bye);
    }

    private static Act withName(Act a, String name) {
        return new Act(a.id, name, a.model, a.skin, a.color, a.accent, a.dj, a.shows, a.encore, a.picture, a.hold, a.hello, a.talk, a.bye);
    }

    static ProgrammeSpec parse(ConfigurationSection yaml) {
        Map<String, Stage> stages = new LinkedHashMap<>();
        ConfigurationSection root = yaml.getConfigurationSection("stages");
        if (root != null) for (String id : root.getKeys(false)) stages.put(id, stage(id, root.getConfigurationSection(id)));
        Map<String, Act> acts = new LinkedHashMap<>();
        ConfigurationSection list = yaml.getConfigurationSection("acts");
        if (list != null) for (String id : list.getKeys(false)) acts.put(id, act(id, list.getConfigurationSection(id)));
        ConfigurationSection other = yaml.getConfigurationSection("other-acts");
        Act fallback = act("artist", other == null ? yaml.createSection("other-acts") : other);
        return new ProgrammeSpec(stages, acts, fallback, yaml.getInt("settings.awake-radius", 80));
    }

    private static Stage stage(String id, ConfigurationSection s) {
        if (s == null || !s.isString("anchor")) throw new IllegalArgumentException("scena '" + id + "' nu are 'anchor'");
        Map<String, double[]> marks = new LinkedHashMap<>();
        ConfigurationSection m = s.getConfigurationSection("marks");
        if (m != null) for (String key : m.getKeys(false)) marks.put(key, vector(m.getList(key)));
        if (!marks.containsKey("front")) throw new IllegalArgumentException("scena '" + id + "' nu are locul 'front' in marks");
        List<double[]> enter = new ArrayList<>();
        for (Object p : s.getList("enter", List.of())) enter.add(vector((List<?>) p));
        List<Piece> kit = new ArrayList<>();
        for (Map<?, ?> raw : s.getMapList("kit")) {
            Object yaw = raw.get("yaw");
            kit.add(new Piece(String.valueOf(raw.get("model")), vector((List<?>) raw.get("offset")), yaw == null ? 0 : ((Number) yaw).floatValue()));
        }
        List<Block> crowd = new ArrayList<>();
        for (Object b : s.getList("fans.blocks", List.of())) {
            List<?> v = (List<?>) b;
            crowd.add(new Block(num(v.get(0)), num(v.get(1)), num(v.get(2)), num(v.get(3))));
        }
        List<List<Light>> calm = new ArrayList<>();
        for (Object look : s.getList("calm", List.of())) {
            List<Light> lights = new ArrayList<>();
            for (Object raw : (List<?>) look) lights.add(light((Map<?, ?>) raw));
            calm.add(lights);
        }
        Map<String, List<String>> rig = new LinkedHashMap<>();
        ConfigurationSection roles = s.getConfigurationSection("rig");
        if (roles != null) for (String role : roles.getKeys(false)) {
            rig.put(role, roles.isList(role) ? roles.getStringList(role) : List.of(String.valueOf(roles.get(role))));
        }
        List<String> dark = s.contains("dark") ? s.getStringList("dark") : rig.values().stream().flatMap(List::stream).distinct().toList();
        return new Stage(id, s.getString("name", id), s.getString("anchor"), s.getString("zone", ""), s.getDouble("radius", 48), s.getDouble("scale", 1),
                s.getBoolean("main"), enter, marks, s.contains("sign") ? vector(s.getList("sign")) : null, s.getStringList("screens"),
                s.getString("speaker", s.getString("anchor")), s.getDouble("volume", 3), rig, dark, kit,
                s.getInt("fans.count"), crowd, s.getDouble("fans.up"), calm);
    }

    public static Light light(Map<?, ?> raw) {
        Map<String, Object> params = new LinkedHashMap<>();
        raw.forEach((k, v) -> {
            if (!k.equals("target") && !k.equals("action") && v != null) params.put(String.valueOf(k), v);
        });
        Object target = raw.get("target");
        // YAML reads a bare on/off as true/false.
        String action = String.valueOf(raw.get("action"));
        return new Light(target instanceof List<?> l ? l.stream().map(String::valueOf).toList() : List.of(String.valueOf(target)),
                action.equals("true") ? "on" : action.equals("false") ? "off" : action, params);
    }

    private static Act act(String id, ConfigurationSection s) {
        return new Act(id, s.getString("name", id), s.getString("model", ""), s.getString("skin", "artist_1"), s.getString("color", "#ff5fb0"),
                s.getString("accent", "#43e0ff"), s.getBoolean("dj"), s.getStringList("shows"), s.getString("encore", ""), s.getString("picture", ""),
                s.getString("fans-hold", ""), s.getStringList("hello"), s.getStringList("talk"), s.getStringList("bye"));
    }

    /**
     * What happens on stage in a part of the song, from the section's name: hook2 and drop are the loud parts, break and
     * out the quiet ones. {@code mark} is the place, {@code move} the animation, {@code energy} how the crowd reacts.
     */
    record Part(String mark, String move, double energy) {
        static Part of(String section, boolean dj) {
            String s = section.toLowerCase(Locale.ROOT);
            String work = dj ? "dj" : "sing";
            Part part = s.startsWith("hook") || s.startsWith("drop") ? new Part("hook", "hype", 1)
                    : s.startsWith("break") ? new Part("break", "dance", 0.45)
                    : s.startsWith("intro") || s.startsWith("out") ? new Part("front", dj ? work : "dance", 0.35)
                    : new Part("front", work, 0.7);
            return dj ? new Part("booth", part.move, part.energy) : part; // a DJ stays at the decks
        }
    }

    private static double[] vector(List<?> raw) {
        if (raw == null || raw.size() != 3) throw new IllegalArgumentException("un loc trebuie sa fie [dreapta, sus, inainte]");
        return new double[]{num(raw.get(0)), num(raw.get(1)), num(raw.get(2))};
    }

    private static double num(Object o) {
        return Double.parseDouble(String.valueOf(o));
    }
}
