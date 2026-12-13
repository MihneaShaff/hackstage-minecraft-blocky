package ro.nibiru.shop;

import org.bukkit.Color;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.EquipmentSlot;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** shop.yml, checked: what is for sale, where, for how much, and the wheel. */
record Shelf(Map<String, Collection> collections, Map<String, Item> items, Map<String, String> racks, int dropStock, Wheel wheel,
             int queue, int merchPoints) {

    /** Reward id of a piece of merch is this plus its id, like its models and pictures. */
    static final String PREFIX = "merch_";
    static final String DROP = "drop";

    record Collection(String id, String name, String art, String text) {
    }

    record Item(String id, String name, String text, int price, String collection, EquipmentSlot slot, Color color, String model, boolean wheel) {
        String reward() {
            return PREFIX + id;
        }

        boolean limited() {
            return collection.equals(DROP);
        }
    }

    static Shelf read(ConfigurationSection yaml) {
        Map<String, Collection> collections = new LinkedHashMap<>();
        ConfigurationSection all = need(yaml, "collections");
        for (String id : all.getKeys(false)) {
            ConfigurationSection c = need(all, id);
            collections.put(id, new Collection(id, c.getString("name", id), c.getString("art", "star"), c.getString("text", "")));
        }
        Map<String, Item> items = new LinkedHashMap<>();
        all = need(yaml, "items");
        for (String id : all.getKeys(false)) {
            ConfigurationSection c = need(all, id);
            String collection = c.getString("collection", "");
            if (!id.matches("[a-z0-9_]{1,40}")) throw new IllegalArgumentException("items: bad id " + id);
            if (!collections.containsKey(collection)) throw new IllegalArgumentException("items." + id + ": no collection '" + collection + "'");
            if (c.getInt("price") < 1) throw new IllegalArgumentException("items." + id + ": price starts at 1");
            EquipmentSlot slot = switch (c.getString("slot", "")) {
                case "head" -> EquipmentSlot.HEAD;
                case "chest" -> EquipmentSlot.CHEST;
                case "legs" -> EquipmentSlot.LEGS;
                default -> throw new IllegalArgumentException("items." + id + ": slot is head, chest or legs");
            };
            items.put(id, new Item(id, c.getString("name", id), c.getString("text", ""), c.getInt("price"), collection, slot,
                    Color.fromRGB(Integer.parseInt(c.getString("color", "#ffffff").substring(1), 16)), c.getString("model", "nibiru:" + PREFIX + id), c.getBoolean("wheel")));
        }
        Map<String, String> racks = new LinkedHashMap<>();
        all = need(yaml, "racks");
        for (String id : all.getKeys(false)) {
            if (!collections.containsKey(all.getString(id))) throw new IllegalArgumentException("racks." + id + ": no such collection");
            racks.put(id, all.getString(id));
        }
        if (items.values().stream().noneMatch(Item::limited)) throw new IllegalArgumentException("items: at least one needs collection drop");
        ConfigurationSection w = need(yaml, "wheel");
        List<Wheel.Segment> segments = new ArrayList<>();
        for (Map<?, ?> m : w.getMapList("segments")) {
            String id = String.valueOf(m.get("id"));
            int discount = number(m, "discount");
            segments.add(new Wheel.Segment(id, String.valueOf(m.get("label")), m.containsKey("text") ? String.valueOf(m.get("text")) : "",
                    "shop_" + id, number(m, "weight"), discount, number(m, "points"), Boolean.TRUE.equals(m.get("merch")), Boolean.TRUE.equals(m.get("again")), number(m, "daily-stock")));
        }
        Wheel wheel = new Wheel(segments, w.getInt("price"), w.getInt("daily-spins"), w.getString("fallback", ""));
        return new Shelf(collections, items, racks, yaml.getInt("drop-stock"), wheel, Math.max(1, w.getInt("queue")), w.getInt("merch-points"));
    }

    private static int number(Map<?, ?> m, String key) {
        return m.get(key) instanceof Number n ? n.intValue() : 0;
    }

    private static ConfigurationSection need(ConfigurationSection in, String key) {
        ConfigurationSection found = in.getConfigurationSection(key);
        if (found == null) throw new IllegalArgumentException("missing: " + (in.getCurrentPath() + "." + key).toLowerCase(Locale.ROOT));
        return found;
    }

    /** The limited item that is sold on this day: they take turns. */
    Item drop(LocalDate day) {
        List<Item> limited = items.values().stream().filter(Item::limited).toList();
        return limited.get((int) Math.floorMod(day.toEpochDay(), (long) limited.size()));
    }

    /** What the collection sells on this day. */
    List<Item> of(String collection, LocalDate day) {
        return collection.equals(DROP) ? List.of(drop(day)) : items.values().stream().filter(i -> i.collection.equals(collection)).toList();
    }

    Optional<Item> reward(String rewardId) {
        return rewardId.startsWith(PREFIX) ? Optional.ofNullable(items.get(rewardId.substring(PREFIX.length()))) : Optional.empty();
    }
}
