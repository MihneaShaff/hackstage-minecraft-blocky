package ro.nibiru.events.stage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bukkit.configuration.file.YamlConfiguration;

record StagePlan(String world, StageBox clear, List<Fill> floor, List<Piece> pieces,
                 List<StageBox> footprint, List<StageBox> restricted, List<StageBox> gates, List<StageBox> edges) {
    record Fill(StageBox box, String block) {}
    record Piece(String id, String model, String anchor, double[] offset, float yaw) {}

    enum Phase { RESTORE, SNAPSHOT, CLEAR, FILL }
    record Work(Phase phase, int index, StageBox box) {}

    /** A phase boundary is global, including where two input boxes overlap. */
    List<Work> rebuild(List<StageBackup> previous) {
        var order = new ArrayList<Work>();
        for (int i = 0; i < previous.size(); i++) order.add(new Work(Phase.RESTORE, i, previous.get(i).box()));
        for (int i = 0; i < footprint.size(); i++) order.add(new Work(Phase.SNAPSHOT, i, footprint.get(i)));
        for (int i = 0; i < footprint.size(); i++) order.add(new Work(Phase.CLEAR, i, footprint.get(i)));
        for (int i = 0; i < floor.size(); i++) order.add(new Work(Phase.FILL, i, floor.get(i).box()));
        return order;
    }

    static StagePlan parse(YamlConfiguration yaml) {
        var section = Objects.requireNonNull(yaml.getConfigurationSection("clear"), "clear");
        String world = name(section.getValues(false), "world");
        StageBox clear = box(section.getValues(false));
        var areas = new ArrayList<StageBox>();
        areas.add(clear);
        areas.addAll(boxes(yaml, "areas"));
        var footprint = StageSnapshots.union(areas);
        int size = footprint.stream().mapToInt(StageBox::size).sum();
        var gates = boxes(yaml, "gates");
        var edges = boxes(yaml, "edges");
        for (StageBox b : gates) {
            if (b.y0() != b.y1() || b.z0() != b.z1() || b.size() > 5 || areas.stream().noneMatch(a -> a.contains(b)))
                throw new IllegalArgumentException("Invalid gate");
        }
        for (StageBox b : edges) {
            if (b.y0() != b.y1() || b.x0() != b.x1() || b.size() > 64 || areas.stream().noneMatch(a -> a.contains(b)))
                throw new IllegalArgumentException("Invalid runway edge");
        }
        List<Fill> floor = new ArrayList<>();
        long total = 0;
        for (var entry : rows(yaml, "floor")) {
            StageBox bounds = box(entry);
            total += bounds.size();
            if (areas.stream().noneMatch(a -> a.contains(bounds)) || total > 2L * size) {
                throw new IllegalArgumentException("floor depășește limitele zonei salvate");
            }
            floor.add(new Fill(bounds, name(entry, "block")));
        }
        List<Piece> pieces = new ArrayList<>();
        var ids = new HashSet<String>();
        for (var entry : rows(yaml, "pieces")) {
            String id = name(entry, "id");
            if (!ids.add(id)) {
                throw new IllegalArgumentException("ID duplicat: " + id);
            }
            float yaw = Float.parseFloat(name(entry, "yaw"));
            if (!Float.isFinite(yaw)) {
                throw new IllegalArgumentException("yaw invalid");
            }
            pieces.add(new Piece(id, name(entry, "model"), name(entry, "anchor"), vector(entry, "offset"), yaw));
        }
        return new StagePlan(world, clear, floor, pieces, footprint, boxes(yaml, "restricted"), gates, edges);
    }

    private static List<StageBox> boxes(YamlConfiguration yaml, String key) {
        return yaml.contains(key) ? rows(yaml, key).stream().map(StagePlan::box).toList() : List.of();
    }

    private static List<Map<?, ?>> rows(YamlConfiguration yaml, String key) {
        var rows = yaml.getMapList(key);
        if (rows.isEmpty() || rows.size() != yaml.getList(key, List.of()).size()) {
            throw new IllegalArgumentException("Listă invalidă: " + key);
        }
        return rows;
    }

    private static String name(Map<?, ?> entry, String key) {
        String value = Objects.toString(entry.get(key), "");
        if (value.isBlank()) {
            throw new IllegalArgumentException("Lipsește " + key);
        }
        return value;
    }

    private static double[] vector(Map<?, ?> entry, String key) {
        if (!(entry.get(key) instanceof List<?> list) || list.size() != 3) {
            throw new IllegalArgumentException("Vector invalid: " + key);
        }
        double[] xyz = new double[3];
        for (int i = 0; i < 3; i++) {
            xyz[i] = Double.parseDouble(list.get(i).toString());
            if (!Double.isFinite(xyz[i])) {
                throw new IllegalArgumentException("Coordonată invalidă: " + key);
            }
        }
        return xyz;
    }

    private static StageBox box(Map<?, ?> entry) {
        double[] a = vector(entry, "min"), b = vector(entry, "max");
        for (int i = 0; i < 3; i++) {
            if (a[i] != (int) a[i] || b[i] != (int) b[i]) {
                throw new IllegalArgumentException("Blocurile trebuie să aibă coordonate întregi");
            }
        }
        return new StageBox((int) a[0], (int) a[1], (int) a[2], (int) b[0], (int) b[1], (int) b[2]);
    }
}
