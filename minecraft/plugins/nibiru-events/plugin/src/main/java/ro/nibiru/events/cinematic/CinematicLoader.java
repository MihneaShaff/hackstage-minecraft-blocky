package ro.nibiru.events.cinematic;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ro.nibiru.events.cinematic.CinematicSpec.Action;
import ro.nibiru.events.cinematic.CinematicSpec.Key;
import ro.nibiru.events.cinematic.CinematicSpec.Orbit;
import ro.nibiru.events.cinematic.CinematicSpec.Overlay;
import ro.nibiru.events.cinematic.CinematicSpec.Shot;
import ro.nibiru.events.util.Durations;

/**
 * Reads {@code cinematics/<id>.yml}. Errors name the file, the shot and the keyframe, text or action, for example
 * {@code presentation: shot 3 'stage': keyframe 2: lipseste 'anchor'}. Format: docs/CINEMATIC.md.
 */
public final class CinematicLoader {

    private static final List<String> ACTIONS = List.of("show", "show-stop", "fixture", "preset", "points", "crowd",
            "host", "drop", "sound", "time", "weather");
    private static final Set<String> FIXTURE_OWN = Set.of("at", "fixture", "action", "pattern", "audience");
    private static final Set<String> AUDIENCES = Set.of("viewer", "world", "all");
    private static final List<String> DEFAULT_SKINS = List.of("teen_1", "teen_2", "teen_3", "teen_4", "artist_1",
            "artist_2", "parent_1", "parent_2", "staff_1", "waiter_1");
    private static final double ORBIT_STEP = 15;

    private CinematicLoader() {
    }

    public static CinematicSpec load(File file) {
        String name = file.getName().replaceFirst("\\.ya?ml$", "");
        return parse(name, YamlConfiguration.loadConfiguration(file));
    }

    public static CinematicSpec parse(String fallbackId, ConfigurationSection yaml) {
        String id = yaml.getString("id", fallbackId);
        try {
            CinematicSpec.CameraMode mode = switch (yaml.getString("camera", "entity").toLowerCase(Locale.ROOT)) {
                case "entity", "display" -> CinematicSpec.CameraMode.ENTITY;
                case "player", "teleport" -> CinematicSpec.CameraMode.PLAYER;
                default -> throw new IllegalArgumentException("'camera' trebuie sa fie entity sau player");
            };
            int smoothing = yaml.getInt("smoothing", 2);
            if (smoothing < 0 || smoothing > 10) {
                throw new IllegalArgumentException("'smoothing' trebuie sa fie intre 0 si 10 tick-uri");
            }
            List<Map<?, ?>> rawShots = yaml.getMapList("shots");
            if (rawShots.isEmpty()) {
                throw new IllegalArgumentException("lipseste lista 'shots'");
            }
            List<Shot> shots = new ArrayList<>();
            for (int i = 0; i < rawShots.size(); i++) {
                shots.add(shot(rawShots.get(i), i + 1));
            }
            return new CinematicSpec(id, yaml.getString("name", id), mode, smoothing, yaml.getDouble("bpm", 0),
                    yaml.getBoolean("stop-shows", true), yaml.getBoolean("skippable", true),
                    yaml.getBoolean("show-points", false), List.copyOf(shots));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(id + ": " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------ shots

    static Shot shot(Map<?, ?> raw, int number) {
        String id = str(raw.get("id"), "shot-" + number);
        String label = "shot " + number + " '" + id + "'";
        try {
            if (raw.get("duration") == null) {
                throw new IllegalArgumentException("lipseste 'duration'");
            }
            double duration = seconds(raw.get("duration"));
            if (duration <= 0) {
                throw new IllegalArgumentException("'duration' trebuie sa fie pozitiv");
            }
            Easing easing = Easing.parse(str(raw.get("easing"), "ease-in-out"));
            String transition = str(raw.get("transition"), "cut").toLowerCase(Locale.ROOT);
            if (!transition.equals("cut") && !transition.equals("glide")) {
                throw new IllegalArgumentException("'transition' trebuie sa fie cut sau glide");
            }
            Object camera = raw.get("camera");
            Object rawOrbit = raw.get("orbit");
            if ((camera == null) == (rawOrbit == null)) {
                throw new IllegalArgumentException("are nevoie de 'camera' (keyframe-uri) sau de 'orbit', nu de amandoua");
            }
            Orbit orbit = null;
            List<Key> keys;
            boolean glide = transition.equals("glide");
            if (rawOrbit != null) {
                if (glide) {
                    throw new IllegalArgumentException("'transition: glide' nu merge cu 'orbit' (foloseste keyframe-uri)");
                }
                orbit = orbit(map(rawOrbit, "orbit"));
                keys = orbitKeys(orbit, duration);
            } else {
                keys = keys(list(camera, "camera"), duration, glide);
            }
            List<Overlay> texts = new ArrayList<>();
            List<?> rawTexts = raw.get("text") == null ? List.of() : list(raw.get("text"), "text");
            for (int i = 0; i < rawTexts.size(); i++) {
                int index = i;
                texts.add(withLabel("text " + (i + 1), () -> overlay(map(rawTexts.get(index), "text"), duration)));
            }
            List<Action> actions = new ArrayList<>();
            List<?> rawActions = raw.get("actions") == null ? List.of() : list(raw.get("actions"), "actions");
            for (int i = 0; i < rawActions.size(); i++) {
                int index = i;
                actions.add(withLabel("action " + (i + 1), () -> action(map(rawActions.get(index), "action"), duration)));
            }
            return new Shot(number, id, duration, easing, glide,
                    raw.get("chapter") == null ? null : String.valueOf(raw.get("chapter")), List.copyOf(keys), orbit,
                    List.copyOf(texts), List.copyOf(actions));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(label + ": " + e.getMessage(), e);
        }
    }

    private interface Part<T> {
        T get();
    }

    private static <T> T withLabel(String label, Part<T> part) {
        try {
            return part.get();
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(label + ": " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------ camera

    /**
     * Keyframes with their times filled in. With {@code glide}, the previous shot's last pose is an implicit first
     * keyframe at 0s (added when playing), so the written keyframes are spread after it and must start after 0s.
     */
    static List<Key> keys(List<?> raw, double duration, boolean glide) {
        if (raw.isEmpty()) {
            throw new IllegalArgumentException("'camera' nu are keyframe-uri");
        }
        int n = raw.size();
        int skip = glide ? 1 : 0;
        double[] at = new double[n + skip];
        List<Map<?, ?>> maps = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int index = i;
            Map<?, ?> m = withLabel("keyframe " + (i + 1), () -> map(raw.get(index), "keyframe"));
            maps.add(m);
            at[i + skip] = m.get("at") == null ? Double.NaN : withLabel("keyframe " + (i + 1), () -> seconds(m.get("at")));
        }
        fillTimes(at, duration);
        List<Key> keys = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Map<?, ?> m = maps.get(i);
            double time = at[i + skip];
            String label = "keyframe " + (i + 1);
            if (time < 0 || time > duration + 1e-9) {
                throw new IllegalArgumentException(label + ": 'at' (" + time + "s) e in afara shot-ului (0-" + duration + "s)");
            }
            if (glide && i == 0 && time <= 0) {
                throw new IllegalArgumentException(label + ": cu 'transition: glide', primul keyframe are nevoie de 'at' > 0");
            }
            if (i + skip > 0 && time < at[i + skip - 1]) {
                throw new IllegalArgumentException(label + ": 'at' e inaintea keyframe-ului anterior");
            }
            keys.add(withLabel(label, () -> key(m, time)));
        }
        return keys;
    }

    /** Keys without {@code at}: first = 0, last = end of the shot, the rest spread evenly between known times. */
    static void fillTimes(double[] at, double duration) {
        int n = at.length;
        if (n == 1) {
            if (Double.isNaN(at[0])) at[0] = 0;
            return;
        }
        if (Double.isNaN(at[0])) at[0] = 0;
        if (Double.isNaN(at[n - 1])) at[n - 1] = duration;
        int last = 0;
        for (int i = 1; i < n; i++) {
            if (!Double.isNaN(at[i])) {
                for (int j = last + 1; j < i; j++) {
                    at[j] = at[last] + (at[i] - at[last]) * (j - last) / (double) (i - last);
                }
                last = i;
            }
        }
    }

    static Key key(Map<?, ?> m, double at) {
        String anchor = requireStr(m, "anchor");
        String lookAt = m.get("look-at") == null ? null : String.valueOf(m.get("look-at"));
        if (lookAt != null && (m.get("yaw") != null || m.get("pitch") != null)) {
            throw new IllegalArgumentException("foloseste 'look-at' sau 'yaw'/'pitch', nu pe amandoua");
        }
        double pitch = num(m.get("pitch"), 0);
        if (pitch < -90 || pitch > 90) {
            throw new IllegalArgumentException("'pitch' trebuie sa fie intre -90 si 90");
        }
        return new Key(at, anchor, vec(m.get("offset"), "offset", new double[3]), num(m.get("yaw"), 0), pitch,
                lookAt, vec(m.get("look-offset"), "look-offset", new double[3]));
    }

    static Orbit orbit(Map<?, ?> m) {
        String anchor = requireStr(m, "anchor");
        double radius = num(m.get("radius"), 20);
        if (radius <= 0) {
            throw new IllegalArgumentException("orbit: 'radius' trebuie sa fie pozitiv");
        }
        return new Orbit(anchor, radius, num(m.get("height"), 10), num(m.get("from-angle"), 0),
                num(m.get("to-angle"), 90), str(m.get("look-at"), anchor),
                vec(m.get("look-offset"), "look-offset", new double[3]));
    }

    /** The orbit as keyframes in the anchor's frame, one every 15 degrees, evenly spaced in time. */
    static List<Key> orbitKeys(Orbit orbit, double duration) {
        double sweep = orbit.toAngle() - orbit.fromAngle();
        int segments = Math.max(2, (int) Math.ceil(Math.abs(sweep) / ORBIT_STEP));
        List<Key> keys = new ArrayList<>();
        for (int i = 0; i <= segments; i++) {
            double f = i / (double) segments;
            double a = Math.toRadians(orbit.fromAngle() + sweep * f);
            double[] offset = {Math.sin(a) * orbit.radius(), orbit.height(), Math.cos(a) * orbit.radius()};
            keys.add(new Key(duration * f, orbit.anchor(), offset, 0, 0, orbit.lookAt(), orbit.lookOffset()));
        }
        return keys;
    }

    // ------------------------------------------------------------------ texts

    static Overlay overlay(Map<?, ?> m, double duration) {
        double at = time(m, duration);
        if (m.get("title") != null || m.get("subtitle") != null) {
            return new CinematicSpec.Title(at, str(m.get("title"), ""), str(m.get("subtitle"), ""),
                    seconds(m.get("fade-in"), 0.5), seconds(m.get("stay"), 3), seconds(m.get("fade-out"), 0.8));
        }
        if (m.get("lower") != null) {
            String side = str(m.get("side"), "left").toLowerCase(Locale.ROOT);
            if (!side.equals("left") && !side.equals("right")) {
                throw new IllegalArgumentException("'side' trebuie sa fie left sau right");
            }
            return new CinematicSpec.Lower(at, String.valueOf(m.get("lower")), seconds(m.get("for"), 4),
                    side.equals("right"), str(m.get("color"), "white"));
        }
        throw new IllegalArgumentException("are nevoie de 'title', 'subtitle' sau 'lower'");
    }

    // ------------------------------------------------------------------ actions

    static Action action(Map<?, ?> m, double duration) {
        List<String> kinds = ACTIONS.stream().filter(m::containsKey).toList();
        if (kinds.size() != 1) {
            throw new IllegalArgumentException("are nevoie de exact una dintre " + ACTIONS
                    + (kinds.isEmpty() ? "" : " (are " + kinds + ")"));
        }
        double at = time(m, duration);
        String kind = kinds.getFirst();
        Object value = m.get(kind);
        return switch (kind) {
            case "show" -> new CinematicSpec.PlayShow(at, String.valueOf(value), audience(m),
                    Boolean.parseBoolean(str(m.get("loop"), "false")));
            case "show-stop" -> new CinematicSpec.StopShow(at, String.valueOf(value));
            case "fixture" -> {
                List<String> targets = value instanceof List<?> l ? l.stream().map(String::valueOf).toList()
                        : List.of(String.valueOf(value));
                Map<String, Object> params = new LinkedHashMap<>();
                m.forEach((k, v) -> {
                    if (!FIXTURE_OWN.contains(String.valueOf(k)) && v != null) params.put(String.valueOf(k), v);
                });
                yield new CinematicSpec.Fixture(at, targets, requireStr(m, "action"), str(m.get("pattern"), "all"),
                        Map.copyOf(params), audience(m));
            }
            case "preset" -> new CinematicSpec.Preset(at, String.valueOf(value), audience(m));
            case "points" -> new CinematicSpec.Points(at, (int) num(value, 0), str(m.get("label"), ""),
                    m.get("anchor") == null ? null : String.valueOf(m.get("anchor")),
                    vec(m.get("offset"), "offset", new double[]{0, 3, 0}));
            case "crowd" -> crowd(at, map(value, "crowd"));
            case "host" -> host(at, map(value, "host"));
            case "drop" -> new CinematicSpec.Drop(at, value instanceof Boolean ? "" : String.valueOf(value));
            case "sound" -> {
                String sound = String.valueOf(value);
                if (!sound.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+")) {
                    throw new IllegalArgumentException("sunet invalid '" + sound + "'");
                }
                yield new CinematicSpec.Sound(at, sound, (float) num(m.get("volume"), 1), (float) num(m.get("pitch"), 1));
            }
            case "time" -> new CinematicSpec.Time(at, timeOfDay(value));
            case "weather" -> {
                String w = String.valueOf(value).toLowerCase(Locale.ROOT);
                if (!w.equals("clear") && !w.equals("rain")) {
                    throw new IllegalArgumentException("'weather' trebuie sa fie clear sau rain");
                }
                yield new CinematicSpec.Weather(at, w.equals("clear"));
            }
            default -> throw new IllegalStateException(kind);
        };
    }

    static CinematicSpec.Crowd crowd(double at, Map<?, ?> m) {
        String layout = str(m.get("layout"), "grid").toLowerCase(Locale.ROOT);
        if (!layout.equals("grid") && !layout.equals("scatter")) {
            throw new IllegalArgumentException("crowd: 'layout' trebuie sa fie grid sau scatter");
        }
        int count = (int) num(m.get("count"), 24);
        if (count < 1 || count > 120) {
            throw new IllegalArgumentException("crowd: 'count' trebuie sa fie intre 1 si 120");
        }
        List<String> skins = m.get("skins") instanceof List<?> l ? l.stream().map(String::valueOf).toList() : DEFAULT_SKINS;
        return new CinematicSpec.Crowd(at, requireStr(m, "anchor"), vec(m.get("offset"), "offset", new double[3]), count,
                layout.equals("grid"), (int) num(m.get("rows"), 4), num(m.get("spacing"), 1.8), num(m.get("radius"), 8),
                m.get("face") == null ? null : String.valueOf(m.get("face")),
                skins.isEmpty() ? DEFAULT_SKINS : skins, num(m.get("bpm"), 0),
                Math.max(0, Math.min(1, num(m.get("energy"), 0.8))), visibleToAll(m),
                keep(m.get("keep")), (long) num(m.get("seed"), 7));
    }

    static CinematicSpec.Host host(double at, Map<?, ?> m) {
        List<String> lines = m.get("lines") instanceof List<?> l ? l.stream().map(String::valueOf).toList() : List.of();
        return new CinematicSpec.Host(at, requireStr(m, "anchor"), vec(m.get("offset"), "offset", new double[3]),
                str(m.get("skin"), "artist_1"), str(m.get("name"), ""),
                m.get("face") == null ? null : String.valueOf(m.get("face")),
                Math.max(0, num(m.get("walk"), 4)), Math.max(1, seconds(m.get("pace"), 8)), lines,
                Math.max(1, seconds(m.get("every"), 3.5)), str(m.get("item"), ""),
                str(m.get("raise-item"), "minecraft:trident"), visibleToAll(m),
                keep(m.get("keep")));
    }

    /** {@code shot} (default) = 1 shot, {@code cinematic} = to the end, a number = that many shots. */
    static int keep(Object raw) {
        String v = str(raw, "shot").trim().toLowerCase(Locale.ROOT);
        if (v.equals("shot")) {
            return 1;
        }
        if (v.equals("cinematic")) {
            return CinematicSpec.KEEP_TO_END;
        }
        try {
            int shots = Integer.parseInt(v);
            if (shots >= 1) {
                return shots;
            }
        } catch (NumberFormatException ignored) {
            // falls through to the error
        }
        throw new IllegalArgumentException("'keep' trebuie sa fie shot, cinematic sau un numar de shot-uri");
    }

    private static boolean visibleToAll(Map<?, ?> m) {
        String visible = str(m.get("visible"), "viewer").toLowerCase(Locale.ROOT);
        if (!visible.equals("viewer") && !visible.equals("all")) {
            throw new IllegalArgumentException("'visible' trebuie sa fie viewer sau all");
        }
        return visible.equals("all");
    }

    private static String audience(Map<?, ?> m) {
        String audience = str(m.get("audience"), "viewer").toLowerCase(Locale.ROOT);
        if (!AUDIENCES.contains(audience)) {
            throw new IllegalArgumentException("'audience' trebuie sa fie viewer, world sau all");
        }
        return audience;
    }

    static long timeOfDay(Object value) {
        String v = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        return switch (v) {
            case "day" -> 1000;
            case "noon" -> 6000;
            case "sunset" -> 12000;
            case "night" -> 13000;
            case "midnight" -> 18000;
            case "sunrise" -> 23000;
            default -> {
                try {
                    long ticks = Long.parseLong(v);
                    if (ticks < 0 || ticks > 24000) throw new NumberFormatException();
                    yield ticks;
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("'time' trebuie sa fie 0-24000 sau day/noon/sunset/night/midnight/sunrise");
                }
            }
        };
    }

    // ------------------------------------------------------------------ helpers

    private static double time(Map<?, ?> m, double duration) {
        double at = m.get("at") == null ? 0 : seconds(m.get("at"));
        if (at < 0 || at > duration + 1e-9) {
            throw new IllegalArgumentException("'at' (" + at + "s) e dupa finalul shot-ului (" + duration + "s)");
        }
        return at;
    }

    static double seconds(Object raw) {
        return Durations.toMillis(raw) / 1000.0;
    }

    private static double seconds(Object raw, double fallback) {
        return raw == null ? fallback : seconds(raw);
    }

    private static Map<?, ?> map(Object raw, String what) {
        if (raw instanceof Map<?, ?> m) {
            return m;
        }
        if (raw instanceof ConfigurationSection s) {
            return s.getValues(false);
        }
        throw new IllegalArgumentException("'" + what + "' trebuie sa fie o mapare {cheie: valoare}");
    }

    private static List<?> list(Object raw, String what) {
        if (raw instanceof List<?> l) {
            return l;
        }
        throw new IllegalArgumentException("'" + what + "' trebuie sa fie o lista");
    }

    private static String requireStr(Map<?, ?> m, String key) {
        Object v = m.get(key);
        if (v == null || String.valueOf(v).isBlank()) {
            throw new IllegalArgumentException("lipseste '" + key + "'");
        }
        return String.valueOf(v);
    }

    private static String str(Object v, String fallback) {
        return v == null ? fallback : String.valueOf(v);
    }

    private static double num(Object v, double fallback) {
        if (v == null) {
            return fallback;
        }
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(v));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + v + "' nu e un numar");
        }
    }

    private static double[] vec(Object raw, String what, double[] fallback) {
        if (raw == null) {
            return fallback;
        }
        if (!(raw instanceof List<?> l) || l.size() != 3) {
            throw new IllegalArgumentException("'" + what + "' trebuie sa fie [dreapta, sus, inainte]");
        }
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) {
            out[i] = num(l.get(i), 0);
        }
        return out;
    }
}
