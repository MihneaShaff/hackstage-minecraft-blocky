package ro.nibiru.ui;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** desk.yml: everything the show control page can do. A click only ever names an entry of these lists. */
record Desk(Map<String, Look> shows, Map<String, Look> looks, Map<String, Tint> colors, Map<String, Control> controls) {

    static final List<String> PATTERNS = List.of("all", "chase", "alternate", "outside-in", "inside-out", "halves");
    /** Animations of the {@code stage_screen_*} models. Their "strobe" stays out: it is faster than 3 flashes a second. */
    static final List<String> SCREENS = List.of("idle", "bars", "wave", "drop", "off");
    private static final int LOOKS = 5, COLORS = 6, CONTROLS = 7;   // what fits on the page
    private static final Set<String> ACTIONS = Set.of("fire", "hold", "blast", "launch", "comet", "mine", "on", "move", "sweep", "flash");

    enum Kind { HIT, TOGGLE, FLASH }

    /** {@code hint} may be null. */
    record Look(String id, Words name, Words hint) {
    }

    record Tint(String id, Words name, TextColor color) {
    }

    /** One thing sent to the targets of a control. */
    record Step(String action, Map<String, Object> params) {
    }

    record Control(String id, Words name, Words hint, Kind kind, List<String> targets, List<Step> steps) {
    }

    /** Where the switches are right now, the same for everyone who has the page open. Plain data, so tests can build the page. */
    record State(boolean ready, List<Stage.Show> shows, String picked, Stage.Running running, Set<String> lit, String color, String pattern, String screens) {
    }

    /** The desk with nothing running, as it is without NibiruEvents. */
    State resting() {
        return new State(false, List.of(), shows.keySet().iterator().next(), null, Set.of(), colors.keySet().iterator().next(),
                PATTERNS.getFirst(), SCREENS.getFirst());
    }

    /** How many steps bring every fixture of a row of {@code n} its turn. */
    static int steps(String pattern, int n) {
        return Math.max(1, switch (pattern) {
            case "all" -> 1;
            case "alternate", "halves" -> 2;
            case "inside-out", "outside-in" -> (n + 1) / 2;
            default -> n;
        });
    }

    static Desk load(YamlConfiguration file) throws Festival.Invalid {
        List<String> problems = new ArrayList<>();
        Map<String, Look> shows = new LinkedHashMap<>(), looks = new LinkedHashMap<>();
        Map<String, Tint> colors = new LinkedHashMap<>();
        Map<String, Control> controls = new LinkedHashMap<>();
        sections(file, "shows", Integer.MAX_VALUE, problems).forEach((id, c) -> shows.put(id, new Look(id, name(c, "shows." + id, problems), Words.read(c, "hint"))));
        sections(file, "looks", LOOKS, problems).forEach((id, c) -> looks.put(id, new Look(id, name(c, "looks." + id, problems), Words.read(c, "hint"))));
        sections(file, "colors", COLORS, problems).forEach((id, c) -> {
            TextColor color = TextColor.fromHexString(c.getString("color", ""));
            if (color == null) problems.add("colors." + id + ": color must be '#rrggbb'");
            colors.put(id, new Tint(id, name(c, "colors." + id, problems), color));
        });
        sections(file, "controls", CONTROLS, problems).forEach((id, c) -> controls.put(id, control(id, c, problems)));
        if (!problems.isEmpty()) throw new Festival.Invalid(problems.stream().map(p -> "desk.yml " + p).toList());
        return new Desk(Collections.unmodifiableMap(shows), Collections.unmodifiableMap(looks), Collections.unmodifiableMap(colors), Collections.unmodifiableMap(controls));
    }

    private static Control control(String id, ConfigurationSection c, List<String> problems) {
        String where = "controls." + id;
        Kind kind = Kind.HIT;
        try {
            kind = Kind.valueOf(c.getString("kind", "").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            problems.add(where + ": kind must be hit, toggle or flash");
        }
        List<String> targets = c.getStringList("targets");
        if (targets.isEmpty()) problems.add(where + ": needs targets");
        List<Step> steps = new ArrayList<>();
        for (Map<?, ?> raw : c.getMapList("do")) {
            Map<String, Object> params = new LinkedHashMap<>();
            raw.forEach((key, value) -> {
                if (value != null) params.put(String.valueOf(key), value);
            });
            String action = String.valueOf(params.remove("action"));
            if (!ACTIONS.contains(action)) problems.add(where + ": unknown action '" + action + "' (write \"on\" in quotes)");
            // "flash" goes through the gate in ShowControl, so it can't be hidden in another kind.
            if (action.equals("flash") != (kind == Kind.FLASH)) problems.add(where + ": the action flash and the kind flash belong together");
            steps.add(new Step(action, Map.copyOf(params)));
        }
        if (steps.isEmpty()) problems.add(where + ": needs at least one step under do:");
        return new Control(id, name(c, where, problems), Words.read(c, "hint"), kind, List.copyOf(targets), List.copyOf(steps));
    }

    private static Words name(ConfigurationSection c, String where, List<String> problems) {
        Words w = Words.read(c, "name");
        if (w == null) problems.add(where + ": name is missing");
        return w == null ? new Words("?", "?") : w;
    }

    private static Map<String, ConfigurationSection> sections(YamlConfiguration file, String key, int most, List<String> problems) {
        Map<String, ConfigurationSection> out = new LinkedHashMap<>();
        ConfigurationSection all = file.getConfigurationSection(key);
        if (all != null) {
            for (String id : all.getKeys(false)) {
                ConfigurationSection c = all.getConfigurationSection(id);
                if (c == null || !id.matches("[a-z0-9][a-z0-9_-]{0,63}")) problems.add(key + "." + id + ": must be a section, with an id of a-z 0-9 - _");
                else out.put(id, c);
            }
        }
        if (out.isEmpty()) problems.add(key + ": needs at least one entry");
        if (out.size() > most) problems.add(key + ": at most " + most + " fit on the page");
        return out;
    }
}
