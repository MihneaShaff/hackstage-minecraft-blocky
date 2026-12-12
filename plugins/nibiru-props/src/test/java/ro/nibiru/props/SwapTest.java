package ro.nibiru.props;

import static org.junit.jupiter.api.Assertions.*;
import static ro.nibiru.props.Ground.*;

import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.*;
import ro.nibiru.core.gen.site.*;
import ro.nibiru.core.gen.zones.*;

class SwapTest {
  /** The three calls in Fun.build and Landmarks.build that make the block landmarks, each run alone on an empty site. */
  private static Map<Swap.Cell, String> generate(String id) throws Exception {
    Site alone = new Site(SITE.map);
    var wheel = Fun.class.getDeclaredMethod("ferrisWheel", Site.class, int.class, int.class);
    var gate = Landmarks.class.getDeclaredMethod("entrance", Site.class, int.class, int.class, boolean.class);
    wheel.setAccessible(true);
    gate.setAccessible(true);
    switch (id) {
      case "wheel" -> wheel.invoke(null, alone, -160, -236);
      case "gate1" -> gate.invoke(null, alone, -318, -246, true);
      case "gate2" -> gate.invoke(null, alone, 214, 166, false);
      default -> fail(id);
    }
    var out = new TreeMap<Swap.Cell, String>(Comparator.comparingInt(Swap.Cell::y).thenComparingInt(Swap.Cell::x).thenComparingInt(Swap.Cell::z));
    // The floor stays, and so does anything a later zone put over the landmark.
    alone.out.forEach((x, y, z, i) -> {
          String state = alone.out.palette().get(i);
          if (y >= FLOOR && !state.equals(Swap.AIR) && state.equals(block(x, y, z))) out.put(new Swap.Cell(x, y, z), state);
        });
    return out;
  }

  private static Map<Swap.Cell, String> shipped(String id) throws Exception {
    return Swap.read(Files.readAllLines(Path.of("src/main/resources/swap/" + id + ".txt")));
  }

  static Set<String> ids() {
    return yaml("swaps.yml").getKeys(false);
  }

  @Test
  void shippedSetsMatchTheGenerator() throws Exception {
    for (String id : ids()) {
      var blocks = generate(id);
      assertTrue(blocks.size() > 500, id + " " + blocks.size());
      if (Boolean.getBoolean("props.write")) Files.write(Path.of("src/main/resources/swap/" + id + ".txt"), Swap.write(blocks));
      assertEquals(blocks, shipped(id), id + " is out of date, run ./gradlew test -PwriteSwaps");
    }
  }

  @Test
  void swapAndBackChangesOnlyTheLandmark() throws Exception {
    for (String id : ids()) {
      var landmark = shipped(id);
      var world = new HashMap<Swap.Cell, String>();
      for (var c : landmark.keySet())
        for (int dx = -2; dx <= 2; dx++)
          for (int dy = -1; dy <= 2; dy++)
            for (int dz = -2; dz <= 2; dz++) world.put(new Swap.Cell(c.x() + dx, c.y() + dy, c.z() + dz), block(c.x() + dx, c.y() + dy, c.z() + dz));
      // A builder replaced one block and the game connected a pair of bars since.
      var cells = new ArrayList<>(landmark.keySet());
      world.put(cells.get(7), "minecraft:oak_sign[rotation=3]");
      cells.stream().filter(c -> landmark.get(c).equals("minecraft:iron_bars")).limit(2)
          .forEach(c -> world.put(c, "minecraft:iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]"));
      var before = Map.copyOf(world);
      var grid = new Swap.Grid() {
            public String get(Swap.Cell c) {
              return world.get(c);
            }

            public void set(Swap.Cell c, String state) {
              assertTrue(landmark.containsKey(c), id + " touched " + c);
              world.put(c, state);
            }
          };
      var saved = Swap.standing(landmark, grid);
      assertEquals(landmark.size() - 1, saved.size());
      Swap.clear(saved, grid);
      before.forEach((c, state) -> assertEquals(saved.containsKey(c) ? Swap.AIR : state, world.get(c)));
      Swap.restore(Swap.read(Swap.write(saved)), grid);
      assertEquals(before, world);
    }
  }

  @Test
  void modelsFitWhereTheBlocksWere() throws Exception {
    for (String id : ids()) {
      var m = new HashMap<String, Object>(yaml("swaps.yml").getConfigurationSection(id).getValues(false));
      m.put("id", id);
      var blocks = shipped(id).keySet();
      var hit = LayoutTest.hits(Prop.read(m)).stream()
              .filter(c -> !blocks.contains(c))
              .map(c -> c + " " + block(c.x(), c.y(), c.z()))
              .collect(Collectors.toSet());
      assertEquals(Set.of(), hit, id);
    }
  }
}
