package ro.nibiru.food;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.bukkit.configuration.ConfigurationSection;

/** {@code food.yml}: restaurants, dishes, extras, prices and texts. Nothing here touches the world. */
record Menu(Settings settings, Map<String, Extra> extras, Map<String, Restaurant> restaurants, List<String> guestLines,
            Map<String, String> texts) {

    record Settings(double view, double speed, double cookMin, double cookMax, int maxItems, int maxOrders, int freeTables,
                    int guests, double waitSeconds, double eatSeconds, int discount, int firstTaste, int stamps) {}

    record Effect(String kind, int seconds) {}

    record Extra(String id, String name, int price, List<Effect> effects) {}

    record Dish(String id, String name, String text, int price, boolean drink, List<Effect> effects, List<Extra> extras) {}

    record Restaurant(String id, String name, String color, String accent, String text, List<String> staff,
                      List<String> lines, List<Dish> dishes) {

        /** The colour for texts: the brand colour, made lighter until it can be read on a dark background. */
        String ink() {
            int rgb = Integer.parseInt(color.substring(1), 16), r = rgb >> 16, g = rgb >> 8 & 255, b = rgb & 255;
            while (.3 * r + .59 * g + .11 * b < 130) {
                r += (255 - r) / 8 + 1;
                g += (255 - g) / 8 + 1;
                b += (255 - b) / 8 + 1;
            }
            return String.format("#%02x%02x%02x", Math.min(r, 255), Math.min(g, 255), Math.min(b, 255));
        }

        /** Changes every day and differs between neighbours. */
        Dish special(long epochDay) {
            return dishes.get(Math.floorMod(epochDay + id.hashCode(), dishes.size()));
        }
    }

    static Menu parse(ConfigurationSection yml) {
        var s = yml.getConfigurationSection("settings");
        var cook = s.getDoubleList("cook-seconds");
        var settings = new Settings(s.getDouble("view-distance", 56), s.getDouble("walk-speed", 2.7),
                cook.isEmpty() ? 9 : cook.getFirst(), cook.isEmpty() ? 16 : cook.getLast(), s.getInt("max-items", 5),
                s.getInt("max-orders", 12), s.getInt("free-tables", 2), s.getInt("guests", 5),
                s.getDouble("wait-minutes", 10) * 60, s.getDouble("eat-minutes", 4) * 60, s.getInt("special-discount", 30),
                s.getInt("first-taste", 5), Math.max(1, s.getInt("stamps", 10)));

        var extras = new LinkedHashMap<String, Extra>();
        var all = yml.getConfigurationSection("extras");
        for (String id : keys(all)) {
            var e = all.getConfigurationSection(id);
            extras.put(id, new Extra(id, e.getString("name", id), e.getInt("price"), effects(e.getStringList("effect"))));
        }

        var restaurants = new LinkedHashMap<String, Restaurant>();
        var ids = new java.util.HashSet<String>();
        all = yml.getConfigurationSection("restaurants");
        for (String id : keys(all)) {
            var r = all.getConfigurationSection(id);
            var dishes = new ArrayList<Dish>();
            for (String dish : keys(r.getConfigurationSection("dishes"))) {
                var d = r.getConfigurationSection("dishes." + dish);
                if (!dish.matches("[a-z0-9_]+") || !ids.add(dish)) throw new IllegalArgumentException("Dish id taken or invalid: " + dish);
                var add = new ArrayList<Extra>();
                for (String extra : d.getStringList("extras")) {
                    if (!extras.containsKey(extra)) throw new IllegalArgumentException(dish + ": no such extra: " + extra);
                    add.add(extras.get(extra));
                }
                if (d.getInt("price") < 1) throw new IllegalArgumentException(dish + ": price must be at least 1");
                dishes.add(new Dish(dish, d.getString("name", dish), d.getString("text", ""), d.getInt("price"),
                        d.getString("kind", "food").equals("drink"), effects(d.getStringList("effect")), List.copyOf(add)));
            }
            if (dishes.isEmpty()) throw new IllegalArgumentException(id + " has no dishes");
            for (String c : new String[]{r.getString("color", ""), r.getString("accent", "#ffffff")})
                if (!c.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException(id + ": colours are #rrggbb");
            restaurants.put(id, new Restaurant(id, r.getString("name", id), r.getString("color"), r.getString("accent", "#ffffff"),
                    r.getString("text", ""), r.getStringList("staff"), r.getStringList("lines"), List.copyOf(dishes)));
        }

        var texts = new TreeMap<String, String>();
        var t = yml.getConfigurationSection("texts");
        for (String key : keys(t)) texts.put(key, t.getString(key));
        return new Menu(settings, extras, restaurants, yml.getStringList("guest-lines"), texts);
    }

    private static Iterable<String> keys(ConfigurationSection section) {
        return section == null ? List.of() : section.getKeys(false);
    }

    static List<Effect> effects(List<String> raw) {
        return raw.stream().map(e -> {
            String[] p = e.trim().split("\\s+");
            return new Effect(p[0], p.length > 1 ? Integer.parseInt(p[1]) : 0);
        }).toList();
    }

    /** What one dish costs today: the special is cheaper, extras are always full price. */
    int price(Dish dish, List<Extra> extras, boolean special) {
        int base = special ? Math.max(1, Math.round(dish.price() * (100 - settings.discount()) / 100f)) : dish.price();
        return base + extras.stream().mapToInt(Extra::price).sum();
    }
}
