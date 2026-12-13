package ro.nibiru.ui;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** festival.yml + menus.yml, checked as a whole: one mistake rejects the new version and the old one stays live. */
record Festival(List<Area> areas, Map<String, Place> places, Map<String, Schedule.Show> shows, Map<String, Menu> menus,
                List<Food> foods, List<String> tour) {

    /** A neighbourhood of the warp page, with its places in the order of the file. */
    record Area(String id, Words name, TextColor color, List<Place> places) {
    }

    /** {@code point} wins over the built-in position, so builders can move a place with /wp set. */
    record Place(String id, Words name, Words about, String icon, TextColor color, String point, String art,
                 double x, double y, double z, float yaw, boolean stamp) {
    }

    record Food(Words name, Words quip, String place) {
    }

    /** {@code text} is null for place buttons, which use the place's own name and icon. */
    record Button(Words text, Words hint, String icon, Action action) {
    }

    record Menu(String id, Words title, String icon, boolean banner, Words body, int columns, List<Button> buttons, Button exit) {
    }

    /** Screens built in code; {@code open/<id>} can point at these too. */
    static final Set<String> BUILT_IN = Set.of("map", "warp", "programme", "passport", "settings", "backstage");

    static final class Invalid extends Exception {
        final List<String> problems;

        Invalid(List<String> problems) {
            super(String.join("; ", problems));
            this.problems = problems;
        }
    }

    List<Place> stampPlaces() {
        return places.values().stream().filter(Place::stamp).toList();
    }

    static Festival load(YamlConfiguration festival, YamlConfiguration menus, Glyphs glyphs) throws Invalid {
        return new Loader(glyphs).load(festival, menus);
    }

    private static final class Loader {
        private final Glyphs glyphs;
        private final List<String> problems = new ArrayList<>();
        private final Map<String, Place> places = new LinkedHashMap<>();
        private final Map<String, Schedule.Show> shows = new LinkedHashMap<>();
        private final Map<String, Menu> menus = new LinkedHashMap<>();
        private final List<Food> foods = new ArrayList<>();

        Loader(Glyphs glyphs) {
            this.glyphs = glyphs;
        }

        Festival load(YamlConfiguration festival, YamlConfiguration menuFile) throws Invalid {
            each(festival, "places", this::place);
            List<Area> areas = areas(festival);
            each(festival, "shows", this::show);
            for (ConfigurationSection f : list(festival, "foods")) {
                foods.add(new Food(words(f, "name", "foods"), words(f, "quip", "foods"), known(f.getString("place"), "foods")));
            }
            if (foods.isEmpty()) problems.add("foods: needs at least one entry");
            List<String> tour = festival.getStringList("tour");
            if (tour.isEmpty()) problems.add("tour: needs at least one place");
            tour.forEach(t -> known(t, "tour"));
            each(menuFile, "menus", this::menu);
            for (String required : List.of("welcome", "hub")) {
                if (!menus.containsKey(required)) problems.add("menus: '" + required + "' is required");
            }
            for (Menu m : menus.values()) {
                for (Button b : m.buttons) check(b.action, m.id, tour.size());
                check(m.exit.action, m.id, tour.size());
            }
            if (!problems.isEmpty()) throw new Invalid(problems);
            return new Festival(areas, Collections.unmodifiableMap(places), Collections.unmodifiableMap(shows),
                    Collections.unmodifiableMap(menus), List.copyOf(foods), List.copyOf(tour));
        }

        private interface Reader {
            void read(String id, ConfigurationSection c, String where);
        }

        private void each(YamlConfiguration file, String key, Reader reader) {
            ConfigurationSection all = file.getConfigurationSection(key);
            if (all == null) {
                problems.add(key + ": missing");
                return;
            }
            for (String id : all.getKeys(false)) {
                String where = key + "." + id;
                ConfigurationSection c = all.getConfigurationSection(id);
                if (c == null) problems.add(where + ": must be a section");
                else if (!id.matches("[a-z0-9][a-z0-9_-]{0,63}")) problems.add(where + ": ids use a-z 0-9 - _");
                else reader.read(id, c, where);
            }
        }

        private void place(String id, ConfigurationSection c, String where) {
            List<Double> at = c.getDoubleList("at");
            if (at.size() < 3) {
                problems.add(where + ": at needs [x, y, z, yaw]");
                return;
            }
            TextColor color = TextColor.fromHexString(c.getString("color", "#ffffff"));
            if (color == null) problems.add(where + ": color must be '#rrggbb'");
            String icon = icon(c, where);
            boolean stamp = c.getBoolean("stamp");
            if (stamp && !glyphs.has("stamp." + icon)) problems.add(where + ": icon '" + icon + "' has no stamp art");
            places.put(id, new Place(id, words(c, "name", where), words(c, "about", where), icon, color, c.getString("point"), c.getString("art", icon),
                    at.get(0), at.get(1), at.get(2), at.size() > 3 ? at.get(3).floatValue() : 0, stamp));
        }

        /** A file from before 0.3.0 has no areas: then every place is in one group. */
        private List<Area> areas(YamlConfiguration festival) {
            if (!festival.contains("areas")) {
                return List.of(new Area("all", new Words("Toate locurile", "All places"), TextColor.color(0xFF5FB0), List.copyOf(places.values())));
            }
            Map<String, List<Place>> members = new LinkedHashMap<>();
            for (Place p : places.values()) {
                String area = festival.getString("places." + p.id + ".area");
                if (area == null) continue;
                if (!festival.isConfigurationSection("areas." + area)) problems.add("places." + p.id + ": no area called '" + area + "'");
                members.computeIfAbsent(area, a -> new ArrayList<>()).add(p);
            }
            List<Area> areas = new ArrayList<>();
            each(festival, "areas", (id, c, where) -> {
                TextColor color = TextColor.fromHexString(c.getString("color", "#ffffff"));
                if (color == null) problems.add(where + ": color must be '#rrggbb'");
                areas.add(new Area(id, words(c, "name", where), color, List.copyOf(members.getOrDefault(id, List.of()))));
            });
            return List.copyOf(areas);
        }

        private void show(String id, ConfigurationSection c, String where) {
            String start = c.getString("start", "").trim();
            LocalTime daily = null;
            LocalDateTime once = null;
            try {
                if (start.length() <= 5) daily = LocalTime.parse(start);
                else once = LocalDateTime.parse(start.replace(' ', 'T'));
            } catch (DateTimeException e) {
                problems.add(where + ": start must be \"HH:mm\" or \"yyyy-MM-dd HH:mm\", got '" + start + "'");
            }
            int minutes = c.getInt("minutes");
            if (minutes < 1 || minutes > 24 * 60) problems.add(where + ": minutes must be 1-1440");
            shows.put(id, new Schedule.Show(id, words(c, "title", where), words(c, "about", where),
                    known(c.getString("place"), where), icon(c, where), daily, once, Duration.ofMinutes(minutes)));
        }

        private void menu(String id, ConfigurationSection c, String where) {
            if (BUILT_IN.contains(id)) problems.add(where + ": this id is a built-in screen");
            List<Button> buttons = new ArrayList<>();
            for (ConfigurationSection b : list(c, "buttons")) buttons.add(button(b, where));
            if (buttons.isEmpty()) problems.add(where + ": needs at least one button");
            int columns = c.getInt("columns", 2);
            if (columns < 1 || columns > 3) problems.add(where + ": columns must be 1-3");
            ConfigurationSection exit = c.getConfigurationSection("exit");
            if (exit == null) {
                problems.add(where + ": needs an exit button");
                return;
            }
            menus.put(id, new Menu(id, words(c, "title", where), icon(c, where), "welcome".equals(c.getString("art")),
                    words(c, "body", where), columns, buttons, button(exit, where)));
        }

        private Button button(ConfigurationSection b, String where) {
            String raw = b.getString("do");
            Action action = Action.parse(raw).orElse(null);
            if (action == null || action.verb().backstage()) {
                problems.add(where + ": unknown action '" + raw + "'");
                action = Action.of(Action.Verb.CLOSE);
            }
            Words text = Words.read(b, "text");
            if (text == null && action.verb() != Action.Verb.PLACE) problems.add(where + ": button '" + raw + "' needs a text");
            return new Button(text, Words.read(b, "hint"), b.contains("icon") ? icon(b, where) : null, action);
        }

        private void check(Action a, String menu, int stops) {
            boolean ok = switch (a.verb()) {
                case OPEN -> menus.containsKey(a.arg()) || BUILT_IN.contains(a.arg());
                case PLACE, GO -> places.containsKey(a.arg());
                case MENU -> false;
                case SHOW, REMIND -> shows.containsKey(a.arg());
                case TOUR -> a.arg().matches("\\d{1,2}") && Integer.parseInt(a.arg()) < stops;
                default -> true;
            };
            if (!ok) problems.add("menus." + menu + ": nothing called '" + a.key().value() + "'");
        }

        private Words words(ConfigurationSection c, String key, String where) {
            Words w = Words.read(c, key);
            if (w == null) problems.add(where + ": " + key + " is missing");
            return w == null ? new Words("?", "?") : w;
        }

        private String icon(ConfigurationSection c, String where) {
            String icon = c.getString("icon", "info");
            if (!glyphs.has("icon." + icon)) problems.add(where + ": no icon called '" + icon + "'");
            return icon;
        }

        private String known(String place, String where) {
            if (place == null || !places.containsKey(place)) problems.add(where + ": no place called '" + place + "'");
            return place;
        }

        /** Lists of maps come out of Bukkit's YAML as raw maps; this turns them back into sections. */
        private static List<ConfigurationSection> list(ConfigurationSection c, String key) {
            List<ConfigurationSection> out = new ArrayList<>();
            for (Map<?, ?> m : c.getMapList(key)) out.add(new YamlConfiguration().createSection("x", m));
            return out;
        }
    }
}
