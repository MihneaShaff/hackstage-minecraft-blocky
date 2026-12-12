package ro.nibiru.props;

import java.util.*;
import org.bukkit.configuration.ConfigurationSection;

/** A model's entry in models.yml. Each seat is x, y, z, turn. {@code bone} is the prefix of the moving bones that carry seats. */
record Kind(double view, int[] solid, boolean hang, List<double[]> seats, String bone, int count) {
  static final Kind PLAIN = new Kind(64, new int[] {1, 1, 1}, false, List.of(), null, 0);

  static Map<String, Kind> read(ConfigurationSection y) {
    var out = new TreeMap<String, Kind>();
    for (String id : y.getKeys(false)) {
      var s = y.getConfigurationSection(id);
      var ride = s.getConfigurationSection("ride");
      var solid = s.getIntegerList("solid");
      out.put(
          id,
          new Kind(
              s.getDouble("view", PLAIN.view),
              solid.isEmpty() ? PLAIN.solid : solid.stream().mapToInt(i -> i).toArray(),
              s.getBoolean("hang"),
              (ride == null ? s : ride)
                  .getList("seats", List.of()).stream()
                      .map(o -> ((List<?>) o).stream().mapToDouble(n -> ((Number) n).doubleValue()).toArray())
                      .toList(),
              ride == null ? null : ride.getString("bone"),
              ride == null ? 0 : ride.getInt("count")));
    }
    return out;
  }
}
