package ro.nibiru.props;

import java.util.*;

/**
 * The blocks of a landmark that a model replaces. Text form: one block per line, {@code x y z state}. A landmark only ever
 * touches the cells in its list, and only where the world still has the block the generator put there.
 */
final class Swap {
  record Cell(int x, int y, int z) {}

  interface Grid {
    String get(Cell c);

    void set(Cell c, String state);
  }

  static final String AIR = "minecraft:air";

  static Map<Cell, String> read(Collection<String> lines) {
    var out = new LinkedHashMap<Cell, String>();
    for (String line : lines) {
      if (line.isBlank() || line.startsWith("#")) continue;
      String[] a = line.split(" ", 4);
      out.put(new Cell(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2])), a[3]);
    }
    return out;
  }

  static List<String> write(Map<Cell, String> blocks) {
    return blocks.entrySet().stream()
        .map(e -> e.getKey().x + " " + e.getKey().y + " " + e.getKey().z + " " + e.getValue())
        .toList();
  }

  /** The landmark's cells that still hold its own material, with their exact live state. */
  static Map<Cell, String> standing(Map<Cell, String> landmark, Grid world) {
    var out = new LinkedHashMap<Cell, String>();
    landmark.forEach(
        (cell, state) -> {
          String live = world.get(cell);
          if (material(live).equals(material(state))) out.put(cell, live);
        });
    return out;
  }

  static void clear(Map<Cell, String> saved, Grid world) {
    saved.keySet().forEach(c -> world.set(c, AIR));
  }

  static void restore(Map<Cell, String> saved, Grid world) {
    saved.forEach(world::set);
  }

  static String material(String state) {
    return state == null ? AIR : state.split("\\[", 2)[0];
  }
}
