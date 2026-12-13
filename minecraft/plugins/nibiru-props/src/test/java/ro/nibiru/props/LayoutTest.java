package ro.nibiru.props;

import static org.junit.jupiter.api.Assertions.*;
import static ro.nibiru.props.Ground.*;

import java.util.*;
import java.util.stream.Collectors;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class LayoutTest {
  static final Map<String, Kind> KINDS = Kind.read(yaml("models.yml"));
  static final List<Prop> LAYOUT = yaml("layout.yml").getMapList("props").stream().map(Prop::read).toList();

  /** Blocks of the generated ground that the model's cubes cut into. */
  static Set<Swap.Cell> hits(Prop p) {
    var out = new HashSet<Swap.Cell>();
    for (Box b : boxes(p))
      for (int x = floor(b.x0() + .1); x <= floor(b.x1() - .1); x++)
        for (int y = Math.max(FLOOR, floor(b.y0() + .1)); y <= floor(b.y1() - .1); y++)
          for (int z = floor(b.z0() + .1); z <= floor(b.z1() - .1); z++) if (!open(block(x, y, z))) out.add(new Swap.Cell(x, y, z));
    return out;
  }

  private static int floor(double v) {
    return (int) Math.floor(v);
  }

  @Test
  void namesOnlyKnownModels() {
    for (String id : KINDS.keySet()) assertTrue(MODELS.containsKey(id), id);
    for (String id : SwapTest.ids()) assertTrue(MODELS.containsKey(yaml("swaps.yml").getString(id + ".model")), id);
    var ids = new HashSet<String>();
    for (Prop p : LAYOUT) {
      assertTrue(MODELS.containsKey(p.model()), p.id() + " " + p.model());
      assertTrue(ids.add(p.id()), "twice: " + p.id());
      assertTrue(p.scale() > 0 && p.scale() <= 4, p.id());
    }
    System.out.println("Layout " + LAYOUT.size() + " " + LAYOUT.stream().collect(Collectors.groupingBy(Prop::group, TreeMap::new, Collectors.counting())));
    assertTrue(LAYOUT.size() >= 60 && LAYOUT.size() <= 125, "props: " + LAYOUT.size());
  }

  @Test
  void survivesTheFile() throws Exception {
    var y = new YamlConfiguration();
    y.set("props", LAYOUT.stream().map(Prop::write).toList());
    var back = new YamlConfiguration();
    back.loadFromString(y.saveToString());
    assertEquals(LAYOUT.stream().map(Prop::write).toList(), back.getMapList("props").stream().map(Prop::read).map(Prop::write).toList());
  }

  @Test
  void standsOnFreeGround() {
    var bad = new ArrayList<String>();
    for (Prop p : LAYOUT) {
      int x = floor(p.x()), y = floor(p.y()), z = floor(p.z());
      if (x < SITE.out.minX() + 2 || x > SITE.out.maxX() - 2 || z < SITE.out.minZ() + 2 || z > SITE.out.maxZ() - 2) bad.add(p.id() + " is outside");
      boolean hang = KINDS.getOrDefault(p.model(), Kind.PLAIN).hang();
      String on = block(x, hang ? y : y - 1, z);
      if (open(on) || on.contains("water")) bad.add(p.id() + " has nothing to hold it: " + on);
      for (var c : hits(p)) if (!hang || c.y() < y) bad.add(p.id() + " is inside " + block(c.x(), c.y(), c.z()) + " " + c);
      for (var c : p.solid() == null ? List.<Swap.Cell>of() : p.cells(KINDS.getOrDefault(p.model(), Kind.PLAIN).solid()))
        if (!open(block(c.x(), c.y(), c.z()))) bad.add(p.id() + " barrier inside " + c);
    }
    assertEquals("", String.join("\n", bad));
  }

  @Test
  void nothingOverlaps() {
    var all = new ArrayList<>(LAYOUT);
    var y = yaml("swaps.yml");
    for (String id : y.getKeys(false)) {
      var m = new HashMap<String, Object>(y.getConfigurationSection(id).getValues(false));
      m.put("id", id);
      all.add(Prop.read(m));
    }
    var boxes = all.stream().map(Ground::boxes).toList();
    var whole = boxes.stream().map(b -> b.stream().reduce(Box::and).orElseThrow()).toList();
    var bad = new ArrayList<String>();
    for (int i = 0; i < all.size(); i++)
      for (int j = 0; j < i; j++) {
        if (!whole.get(i).hits(whole.get(j), 0)) continue;
        // Festoon cords are made to be joined end to end.
        if (all.get(i).model().equals("fur_festoon") && all.get(j).model().equals("fur_festoon")) continue;
        var other = boxes.get(j);
        if (boxes.get(i).stream().anyMatch(a -> other.stream().anyMatch(b -> a.hits(b, .06)))) bad.add(all.get(i).id() + " and " + all.get(j).id());
      }
    assertEquals("", String.join("\n", bad));
  }

  /** Every place in the guide can be walked to from the entrance along a lane three blocks wide, with and without the props. */
  @Test
  void pathsStayOpen() {
    var y = YamlConfiguration.loadConfiguration(new java.io.File("../nibiru-ui/src/main/resources/festival.yml")).getConfigurationSection("places");
    var before = walk(Set.of());
    var taken = new HashSet<Long>();
    for (Prop p : LAYOUT)
      for (Box b : boxes(p))
        if (b.y0() < FLOOR + 1.9)
          for (int x = floor(b.x0() + .1); x <= floor(b.x1() - .1); x++) for (int z = floor(b.z0() + .1); z <= floor(b.z1() - .1); z++) taken.add(key(x, z));
    var after = walk(taken);
    var open = new TreeSet<String>();
    for (String id : y.getKeys(false)) {
      var at = y.getIntegerList(id + ".at");
      if (near(before, at)) open.add(id);
      assertEquals(near(before, at), near(after, at), id);
    }
    System.out.println("Walkable places " + open.size() + " of " + y.getKeys(false).size() + ", lane cells " + before.size() + " -> " + after.size());
    assertTrue(open.size() >= 12, open.toString());
  }

  private static long key(int x, int z) {
    return (long) x << 32 | z & 0xffffffffL;
  }

  private static boolean near(Set<Long> lanes, List<Integer> at) {
    for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) if (lanes.contains(key(at.get(0) + dx, at.get(2) + dz))) return true;
    return false;
  }

  private static Set<Long> walk(Set<Long> taken) {
    var free = new HashSet<Long>();
    for (int x = SITE.out.minX(); x <= SITE.out.maxX(); x++)
      for (int z = SITE.out.minZ(); z <= SITE.out.maxZ(); z++)
        if (!taken.contains(key(x, z)) && open(block(x, FLOOR, z)) && open(block(x, FLOOR + 1, z))) {
          String floor = block(x, FLOOR - 1, z);
          if (!open(floor) && !floor.contains("water")) free.add(key(x, z));
        }
    var seen = new HashSet<Long>();
    var todo = new ArrayDeque<int[]>(List.of(new int[] {-299, -246}));
    while (!todo.isEmpty()) {
      int[] c = todo.poll();
      if (seen.contains(key(c[0], c[1]))) continue;
      boolean wide = true;
      for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) wide &= free.contains(key(c[0] + dx, c[1] + dz));
      if (!wide) continue;
      seen.add(key(c[0], c[1]));
      for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) todo.add(new int[] {c[0] + d[0], c[1] + d[1]});
    }
    return seen;
  }
}
