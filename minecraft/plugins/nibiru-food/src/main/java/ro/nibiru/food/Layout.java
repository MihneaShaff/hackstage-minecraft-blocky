package ro.nibiru.food;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** {@code layouts/food.json}: where everything stands, in absolute world coordinates (docs/RESORT-PLAN.md). */
record Layout(List<Model> models, Map<String, Site> sites) {

    /** x, y, z, yaw. */
    record Spot(double x, double y, double z, float yaw) {
        Spot forward(double blocks) {
            double a = Math.toRadians(yaw);
            return new Spot(x - Math.sin(a) * blocks, y, z + Math.cos(a) * blocks, yaw);
        }

        Spot up(double blocks) {
            return new Spot(x, y + blocks, z, yaw);
        }

        double flat(double ox, double oz) {
            return Math.hypot(x - ox, z - oz);
        }

        /** Yaw that looks from here to a place. */
        float towards(double ox, double oz) {
            return (float) Math.toDegrees(Math.atan2(x - ox, oz - z));
        }
    }

    record Model(String id, Spot at) {}

    enum Area { INSIDE, TERRACE, ROOF;
        static Area of(int table) {
            return table >= 100 ? ROOF : table >= 50 ? TERRACE : INSIDE;
        }
    }

    /** {@code at} is the middle of the table top. */
    record Table(int number, Spot at, List<Spot> seats) {
        Area area() {
            return Area.of(number);
        }
    }

    record Box(double x1, double y1, double z1, double x2, double y2, double z2) {
        boolean near(double x, double y, double z, double margin) {
            return x >= x1 - margin && x <= x2 + 1 + margin && y >= y1 - margin && y <= y2 + 1 + margin
                    && z >= z1 - margin && z <= z2 + 1 + margin;
        }
    }

    record Site(String id, List<Spot> kiosks, List<Table> tables, Spot locators, Spot pass, Spot screen, List<Spot> staff,
                Spot door, List<Box> boxes) {

        /** Everything needed to serve somebody is there. */
        List<String> missing() {
            var out = new ArrayList<String>();
            if (kiosks.isEmpty()) out.add(id + ".kiosk.1");
            if (pass == null) out.add(id + ".pass");
            if (staff.isEmpty()) out.add(id + ".staff.1");
            if (door == null) out.add(id + ".door");
            if (tables.isEmpty()) out.add(id + ".table.1");
            for (Table t : tables) if (t.seats.isEmpty()) out.add(id + ".seat." + t.number + ".1");
            return out;
        }

        boolean open() {
            return !kiosks.isEmpty() && pass != null && !staff.isEmpty();
        }

        boolean near(double x, double y, double z, double margin) {
            for (Box b : boxes) if (b.near(x, y, z, margin)) return true;
            return false;
        }
    }

    static Layout parse(Reader json) {
        JsonObject root = JsonParser.parseReader(json).getAsJsonObject();
        var models = new ArrayList<Model>();
        if (root.has("models")) for (var e : root.getAsJsonArray("models")) {
            var m = e.getAsJsonObject();
            var at = m.getAsJsonArray("at");
            models.add(new Model(m.get("id").getAsString(), new Spot(at.get(0).getAsDouble(), at.get(1).getAsDouble(),
                    at.get(2).getAsDouble(), m.has("yaw") ? m.get("yaw").getAsFloat() : 0)));
        }
        var points = new TreeMap<String, Spot>();
        if (root.has("points")) for (var e : root.getAsJsonObject("points").entrySet()) {
            var at = e.getValue().getAsJsonArray();
            points.put(e.getKey(), new Spot(at.get(0).getAsDouble(), at.get(1).getAsDouble(), at.get(2).getAsDouble(),
                    at.size() > 3 ? at.get(3).getAsFloat() : 0));
        }
        var boxes = new HashMap<String, List<Box>>();
        if (root.has("boxes")) for (var e : root.getAsJsonObject("boxes").entrySet()) {
            var b = e.getValue().getAsJsonArray();
            double[] v = new double[6];
            for (int i = 0; i < 6; i++) v[i] = b.get(i).getAsDouble();
            boxes.computeIfAbsent(e.getKey().split("\\.")[0], k -> new ArrayList<>()).add(new Box(Math.min(v[0], v[3]),
                    Math.min(v[1], v[4]), Math.min(v[2], v[5]), Math.max(v[0], v[3]), Math.max(v[1], v[4]), Math.max(v[2], v[5])));
        }

        var sites = new LinkedHashMap<String, Site>();
        points.keySet().stream().map(k -> k.split("\\.")[0]).distinct().forEach(id -> {
            var tables = new ArrayList<Table>();
            numbered(points, id + ".table.").forEach((n, at) ->
                    tables.add(new Table(n, at, List.copyOf(numbered(points, id + ".seat." + n + ".").values()))));
            var kiosks = List.copyOf(numbered(points, id + ".kiosk.").values());
            var own = boxes.get(id);
            if (own == null) {   // no boxes: everything that belongs to it, with room to walk around
                own = new ArrayList<>();
                for (var e : points.entrySet()) if (e.getKey().startsWith(id + ".")) {
                    Spot p = e.getValue();
                    own.add(new Box(p.x - 4, p.y - 2, p.z - 4, p.x + 4, p.y + 3, p.z + 4));
                }
            }
            sites.put(id, new Site(id, kiosks, List.copyOf(tables), points.get(id + ".locators"), points.get(id + ".pass"),
                    points.get(id + ".screen"), List.copyOf(numbered(points, id + ".staff.").values()),
                    points.get(id + ".door"), List.copyOf(own)));
        });
        return new Layout(List.copyOf(models), sites);
    }

    private static TreeMap<Integer, Spot> numbered(Map<String, Spot> points, String prefix) {
        var out = new TreeMap<Integer, Spot>();
        points.forEach((k, v) -> {
            if (k.startsWith(prefix) && k.substring(prefix.length()).matches("\\d{1,5}"))
                out.put(Integer.parseInt(k.substring(prefix.length())), v);
        });
        return out;
    }
}
