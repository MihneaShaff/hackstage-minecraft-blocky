package ro.nibiru.events.arena;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import ro.nibiru.events.programme.ProgrammeSpec;

/**
 * One light show of the playlist in {@code programme/lightshows.yml}: looks at the start of the song's sections and pulses on its
 * beat grid, so it fits any song of the programme. Fixture targets may name parts of the stage's rig ({@code act-wash}), as in act
 * shows.
 *
 * @param night  the sky goes dark for the audience while it runs (lasers read better), and comes back after
 * @param looks  by the start of a section's name; {@code other} for the rest
 * @param end    when the song ends
 */
public record LightShow(String id, String name, boolean night, Map<String, List<ProgrammeSpec.Light>> looks, List<Pulse> pulses,
                        List<ProgrammeSpec.Light> end) {

    /** Every {@code every} beats inside the sections named in {@code in} (all sections when empty), from beat {@code offset}. */
    public record Pulse(List<String> in, int every, int offset, List<ProgrammeSpec.Light> lights, String preset, List<String> colors,
                        Map<String, Object> screen) {

        public boolean fires(String section, long beat) {
            return beat >= offset && (beat - offset) % every == 0 && (in.isEmpty() || in.stream().anyMatch(section::startsWith));
        }

        /** The colour of the n-th time it fires, when the pulse has a list of them. */
        public String color(long count) {
            return colors.isEmpty() ? null : colors.get((int) Math.floorMod(count, colors.size()));
        }
    }

    public List<ProgrammeSpec.Light> look(String section) {
        return looks.entrySet().stream().filter(e -> !e.getKey().equals("other") && section.startsWith(e.getKey())).map(Map.Entry::getValue)
                .findFirst().orElse(looks.getOrDefault("other", List.of()));
    }

    /** {@code playlist} and {@code shows} of the file. Throws on a show that breaks the rules, naming it. */
    public static List<LightShow> playlist(ConfigurationSection yaml) {
        ConfigurationSection shows = yaml.getConfigurationSection("shows");
        List<String> ids = yaml.getStringList("playlist");
        if (ids.isEmpty() && shows != null) ids = List.copyOf(shows.getKeys(false));
        List<LightShow> out = new ArrayList<>();
        for (String id : ids) {
            ConfigurationSection s = shows == null ? null : shows.getConfigurationSection(id);
            if (s == null) throw new IllegalArgumentException("playlist: nu exista show-ul de lumini '" + id + "'");
            out.add(parse(id, s));
        }
        return out;
    }

    static LightShow parse(String id, ConfigurationSection s) {
        Map<String, List<ProgrammeSpec.Light>> looks = new LinkedHashMap<>();
        ConfigurationSection l = s.getConfigurationSection("looks");
        if (l != null) for (String key : l.getKeys(false)) looks.put(key, lights(l.getList(key)));
        List<Pulse> pulses = new ArrayList<>();
        for (Map<?, ?> raw : s.getMapList("pulses")) {
            int every = raw.get("every") instanceof Number n ? n.intValue() : 1;
            int offset = raw.get("offset") instanceof Number n ? n.intValue() : 0;
            List<ProgrammeSpec.Light> lights = raw.get("lights") instanceof List<?> list ? lights(list) : List.of();
            String preset = raw.get("preset") == null ? "" : String.valueOf(raw.get("preset"));
            List<String> in = raw.get("in") instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
            List<String> colors = raw.get("colors") instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
            Map<String, Object> screen = new LinkedHashMap<>();
            if (raw.get("screen") instanceof Map<?, ?> m) m.forEach((k, v) -> screen.put(String.valueOf(k), v));
            if (every < 1) throw new IllegalArgumentException(id + ": every trebuie sa fie cel putin 1 bataie");
            if (lights.isEmpty() && preset.isBlank() && screen.isEmpty()) throw new IllegalArgumentException(id + ": un puls fara lights, preset sau screen");
            // Photosensitivity (docs/STAGE-FX.md): presets may hold blinders, so they count as flashes too.
            boolean flashes = !preset.isBlank() || lights.stream().anyMatch(LightShow::flash);
            if (flashes && every < 2) throw new IllegalArgumentException(id + ": un puls cu flash sau preset are nevoie de every: 2 sau mai mult");
            if (lights.stream().anyMatch(x -> x.params().containsKey("repeat"))) throw new IllegalArgumentException(id + ": fara repeat in pulsuri");
            pulses.add(new Pulse(in, every, offset, lights, preset, colors, screen));
        }
        if (looks.isEmpty() && pulses.isEmpty()) throw new IllegalArgumentException(id + ": nici looks, nici pulses");
        return new LightShow(id, s.getString("name", id), "night".equals(s.getString("sky")), looks, pulses, lights(s.getList("end")));
    }

    static boolean flash(ProgrammeSpec.Light light) {
        return light.action().equals("flash") || light.targets().stream().anyMatch(t -> t.contains("flash") || t.contains("blinder") || t.contains("strobe"));
    }

    private static List<ProgrammeSpec.Light> lights(List<?> raw) {
        return raw == null ? List.of() : raw.stream().map(x -> ProgrammeSpec.light((Map<?, ?>) x)).toList();
    }
}
