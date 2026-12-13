package ro.nibiru.events.life;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import ro.nibiru.events.util.Durations;

/**
 * What {@code life.yml} describes: areas (zones that feel alive), their NPCs, the scene those NPCs play in a loop,
 * and the short intro a player sees on arrival. Parsing only; {@link LifeService} runs it. Format: docs/ZONE-LIFE.md.
 */
public final class LifeSpec {

    private LifeSpec() {
    }

    /** {@code once}: first visit only; {@code daily}: first visit each day; {@code always}: every visit (10 min apart). */
    public enum Repeat { ONCE, DAILY, ALWAYS }

    public record Area(
            String id,
            String name,
            String center,
            double[] fallback,
            String zone,
            double radius,
            double viewDistance,
            Intro intro,
            Map<String, Npc> npcs,
            Scene scene,
            Groove groove,
            Lights lights) {

        public Area(String id, String name, String center, double[] fallback, String zone, double radius,
                    double viewDistance, Intro intro, Map<String, Npc> npcs, Scene scene) {
            this(id, name, center, fallback, zone, radius, viewDistance, intro, npcs, scene, Groove.NONE, Lights.NONE);
        }
    }

    /**
     * NPCs that dance non-stop on the beat of a clock ({@code bpm}); selectors as in scene beats ({@code dancer*}).
     * An NPC whose id starts with {@code dj} plays the DJ moves (nods, hands on the decks).
     */
    public record Groove(double bpm, List<String> npcs) {
        public static final Groove NONE = new Groove(0, List.of());

        public boolean selects(String npcId) {
            for (String s : npcs) {
                if (s.equals("*") || s.equals(npcId) || (s.endsWith("*") && npcId.startsWith(s.substring(0, s.length() - 1)))) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * Fixtures from fixtures.yml the area keeps lit while it is active, seen only by players within {@code radius}:
     * every {@code every} seconds each target gets the next colour of the list and a new sweep.
     */
    public record Lights(List<String> targets, List<String> colors, double radius, double every, double swing) {
        public static final Lights NONE = new Lights(List.of(), List.of(), 0, 8, 25);
    }

    public record Npc(
            String id,
            double[] offset,
            double[] lookAt,
            String name,
            boolean showName,
            String skin,
            boolean slim,
            String mainHand,
            String offHand,
            String head,
            String pose,
            List<String> talk, List<double[]> path, String pickup,
            /* Operators only: the line when the action starts, and the line while it is closed. */
            String start, String closed) {
    }

    public record Beat(double at, String npc, String say, String anim, String sound, String particle) {
    }

    public record Scene(double every, List<Beat> beats) {
        public static final Scene EMPTY = new Scene(30, List.of());
    }

    public record Line(double at, String text) {
    }

    public record CameraKey(double at, double[] offset, double[] look) {
    }

    public record Intro(
            boolean enabled,
            Repeat repeat,
            String title,
            String subtitle,
            List<Line> lines,
            List<CameraKey> camera,
            String sound) {

        public double length() {
            double end = 0;
            for (CameraKey key : camera) {
                end = Math.max(end, key.at());
            }
            for (Line line : lines) {
                end = Math.max(end, line.at() + 2);
            }
            return Math.max(3, end);
        }
    }

    /** Default camera: a slow pass in front of the place, looking into it. */
    static final List<CameraKey> DEFAULT_CAMERA = List.of(
            new CameraKey(0, new double[]{10, 7, -12}, new double[]{0, 2, 8}),
            new CameraKey(3, new double[]{0, 9, -16}, new double[]{0, 2, 8}),
            new CameraKey(6, new double[]{-10, 6, -12}, new double[]{0, 2, 8}));

    // ------------------------------------------------------------------ parsing

    public static Area area(String id, ConfigurationSection s) {
        String center = s.getString("center", id);
        double[] fallback = s.contains("at") ? vec(s.getDoubleList("at"), 4) : null;
        ConfigurationSection trigger = s.getConfigurationSection("trigger");
        String zone = trigger == null ? null : trigger.getString("zone");
        double radius = trigger == null ? 0 : trigger.getDouble("radius", 0);
        Map<String, Npc> npcs = new LinkedHashMap<>();
        ConfigurationSection npcRoot = s.getConfigurationSection("npcs");
        if (npcRoot != null) {
            for (String npcId : npcRoot.getKeys(false)) {
                npcs.put(npcId, npc(npcId, npcRoot.getConfigurationSection(npcId)));
            }
        }
        return new Area(id, s.getString("name", id), center, fallback, zone, radius,
                s.getDouble("view-distance", 64), intro(s.getConfigurationSection("intro")), npcs,
                scene(s.getConfigurationSection("scene")), groove(s.getConfigurationSection("groove")),
                lights(s.getConfigurationSection("lights")));
    }

    static Groove groove(ConfigurationSection s) {
        if (s == null) return Groove.NONE;
        List<String> npcs = s.isList("npcs") ? s.getStringList("npcs") : List.of(s.getString("npcs", "*"));
        return new Groove(Math.max(40, Math.min(200, s.getDouble("bpm", 120))), List.copyOf(npcs));
    }

    static Lights lights(ConfigurationSection s) {
        if (s == null) return Lights.NONE;
        List<String> colors = s.getStringList("colors");
        return new Lights(List.copyOf(s.getStringList("targets")), colors.isEmpty() ? List.of("white") : List.copyOf(colors),
                s.getDouble("radius", 24), Math.max(2, seconds(s.get("every"), 8)), s.getDouble("swing", 25));
    }

    static Npc npc(String id, ConfigurationSection s) {
        if (s == null) {
            throw new IllegalArgumentException("NPC '" + id + "' fara setari");
        }
        List<Double> look = s.getDoubleList("look-at");
        String skin = s.getString("skin", "");
        if (skin.isBlank()) {
            skin = NpcSkins.choose(s.getString("role", id), id);
        }
        boolean slim = s.contains("model") ? "slim".equalsIgnoreCase(s.getString("model"))
                : s.getBoolean("slim", NpcSkins.slim(skin));
        return new Npc(id,
                vec(s.getDoubleList("offset"), 3),
                look.size() == 3 ? vec(look, 3) : null,
                s.getString("name", ""),
                s.getBoolean("show-name", false),
                skin, slim,
                s.getString("item", ""),
                s.getString("offhand", ""),
                s.getString("head", ""),
                s.getString("pose", "standing"),
                s.getStringList("talk"),
                s.getList("path", List.of()).stream().map(point -> {
                    if (!(point instanceof List<?> triple) || triple.size()!=3)
                        throw new IllegalArgumentException(s.getCurrentPath() + ".path: foloseste [[x, y, z]]");
                    return vec(point, 3);
                }).toList(), s.getString("pickup", ""),
                s.getString("start", ""), s.getString("closed", ""));
    }

    static Scene scene(ConfigurationSection s) {
        if (s == null) {
            return Scene.EMPTY;
        }
        List<Beat> beats = new ArrayList<>();
        for (Map<?, ?> raw : s.getMapList("beats")) {
            beats.add(new Beat(seconds(raw.get("at"), 0), str(raw.get("npc"), "*"), str(raw.get("say"), ""),
                    str(raw.get("anim"), ""), str(raw.get("sound"), ""), str(raw.get("particle"), "")));
        }
        double every = seconds(s.get("every"), 30);
        for (Beat beat : beats) {
            every = Math.max(every, beat.at() + 1);
        }
        return new Scene(every, List.copyOf(beats));
    }

    static Intro intro(ConfigurationSection s) {
        if (s == null) {
            return new Intro(false, Repeat.DAILY, "", "", List.of(), DEFAULT_CAMERA, "");
        }
        List<Line> lines = new ArrayList<>();
        for (Map<?, ?> raw : s.getMapList("lines")) {
            lines.add(new Line(seconds(raw.get("at"), 0), str(raw.get("text"), "")));
        }
        List<CameraKey> camera = new ArrayList<>();
        for (Map<?, ?> raw : s.getMapList("camera")) {
            camera.add(new CameraKey(seconds(raw.get("at"), 0), vec(raw.get("offset"), 3), vec(raw.get("look"), 3)));
        }
        Repeat repeat;
        try {
            repeat = Repeat.valueOf(s.getString("repeat", "daily").toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            repeat = Repeat.DAILY;
        }
        return new Intro(s.getBoolean("enabled", true), repeat, s.getString("title", ""), s.getString("subtitle", ""),
                List.copyOf(lines), camera.isEmpty() ? DEFAULT_CAMERA : List.copyOf(camera),
                s.getString("sound", "minecraft:ui.toast.in"));
    }

    static double seconds(Object value, double fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        Duration d = Durations.toDuration(String.valueOf(value));
        return d.toMillis() / 1000.0;
    }

    static double[] vec(Object value, int size) {
        double[] out = new double[size];
        if (value instanceof List<?> list) {
            for (int i = 0; i < Math.min(size, list.size()); i++) {
                Object v = list.get(i);
                out[i] = v instanceof Number n ? n.doubleValue() : Double.parseDouble(String.valueOf(v));
            }
        }
        return out;
    }

    private static String str(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }
}
