package ro.nibiru.props;

import java.util.*;

/**
 * One placed model. The front of a model (north in Blockbench) looks along {@code yaw}: 0 south, 90 west, 180 north.
 *
 * @param animation null plays "idle" when the model has it, "none" plays nothing
 * @param solid null for no barriers, empty for the footprint in models.yml, else width, height, depth
 */
record Prop(
    String id, String model, double x, double y, double z, double yaw, double scale, String animation, int[] solid, boolean seats) {

  static Prop read(Map<?, ?> m) {
    Object solid = m.get("solid");
    return new Prop(
        Objects.requireNonNull(m.get("id"), "id").toString(),
        Objects.requireNonNull(m.get("model"), "model").toString(),
        num(m, "x", null),
        num(m, "y", null),
        num(m, "z", null),
        num(m, "yaw", 0.),
        num(m, "scale", 1.),
        m.get("animation") == null ? null : m.get("animation").toString(),
        solid instanceof List<?> l ? box(l) : Boolean.TRUE.equals(solid) ? new int[0] : null,
        !"none".equals(m.get("seats")));
  }

  private static double num(Map<?, ?> m, String key, Double fallback) {
    if (m.get(key) instanceof Number n) return n.doubleValue();
    if (m.get(key) == null && fallback != null) return fallback;
    throw new IllegalArgumentException(key + " must be a number");
  }

  private static int[] box(List<?> l) {
    if (l.size() != 3) throw new IllegalArgumentException("solid must be [width, height, depth]");
    return l.stream().mapToInt(o -> ((Number) o).intValue()).toArray();
  }

  Map<String, Object> write() {
    var m = new LinkedHashMap<String, Object>();
    m.put("id", id);
    m.put("model", model);
    m.put("x", x);
    m.put("y", y);
    m.put("z", z);
    m.put("yaw", yaw);
    m.put("scale", scale);
    if (animation != null) m.put("animation", animation);
    if (solid != null) m.put("solid", solid.length == 0 ? true : Arrays.stream(solid).boxed().toList());
    m.put("seats", seats ? "auto" : "none");
    return m;
  }

  Prop moved(double x, double y, double z, double yaw) {
    return new Prop(id, model, x, y, z, yaw, scale, animation, solid, seats);
  }

  /** beach-lounger-3 belongs to the group beach. */
  String group() {
    return id.split("-", 2)[0];
  }

  /** World position of a point given in the model's own axes. BetterModel turns models to face their yaw. */
  double[] at(double lx, double ly, double lz) {
    double cos = Math.cos(Math.toRadians(yaw)) * scale, sin = Math.sin(Math.toRadians(yaw)) * scale;
    return new double[] {x - lx * cos + lz * sin, y + ly * scale, z - lx * sin - lz * cos};
  }

  /** Blocks whose centre lies in the width × height × depth footprint. */
  List<Swap.Cell> cells(int[] size) {
    double cos = Math.cos(Math.toRadians(yaw)), sin = Math.sin(Math.toRadians(yaw));
    double w = size[0] * scale / 2, d = size[2] * scale / 2;
    int r = (int) Math.ceil(Math.hypot(w, d)), bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
    var out = new ArrayList<Swap.Cell>();
    for (int cx = bx - r; cx <= bx + r; cx++)
      for (int cz = bz - r; cz <= bz + r; cz++) {
        double dx = cx + .5 - x, dz = cz + .5 - z;
        if (Math.abs(dx * cos + dz * sin) >= w - 1e-6 || Math.abs(dx * sin - dz * cos) >= d - 1e-6) continue;
        for (int h = 0; h < Math.max(1, Math.round(size[1] * scale)); h++) out.add(new Swap.Cell(cx, by + h, cz));
      }
    return out;
  }
}
