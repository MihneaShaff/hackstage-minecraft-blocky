package ro.nibiru.props;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PropTest {
  private static Prop prop(double yaw, int... solid) {
    return new Prop("bar-table-1", "m", 10.5, 80, 20.5, yaw, 1, null, solid, true);
  }

  @Test
  void frontLooksAlongTheYaw() {
    double[][] front = {{0, 10.5, 21.5}, {90, 9.5, 20.5}, {180, 10.5, 19.5}, {-90, 11.5, 20.5}};
    for (double[] f : front) assertArrayEquals(new double[] {f[1], 80, f[2]}, prop(f[0]).at(0, 0, -1), 1e-9);
    assertArrayEquals(new double[] {9.5, 81, 20.5}, prop(0).at(1, 1, 0), 1e-9);
  }

  @Test
  void barriersFollowTheFootprint() {
    assertEquals(Set.of(new Swap.Cell(9, 80, 20), new Swap.Cell(10, 80, 20), new Swap.Cell(11, 80, 20)), Set.copyOf(prop(0).cells(new int[] {3, 1, 1})));
    assertEquals(Set.of(new Swap.Cell(10, 80, 19), new Swap.Cell(10, 80, 20), new Swap.Cell(10, 80, 21)), Set.copyOf(prop(90).cells(new int[] {3, 1, 1})));
    assertEquals(3, prop(0).cells(new int[] {1, 3, 1}).size());
  }

  @Test
  void survivesSaving() {
    for (Prop p : List.of(prop(0), prop(-45, 3, 2, 1), new Prop("a", "m", 1, 2, 3, 4, 1.5, "none", null, false))) {
      Prop q = Prop.read(p.write());
      assertEquals(p.write(), q.write());
      assertArrayEquals(p.solid(), q.solid());
    }
    assertEquals("bar", prop(0).group());
    assertThrows(IllegalArgumentException.class, () -> Prop.read(Map.of("id", "a", "model", "m", "x", "east", "y", 1, "z", 1)));
    assertThrows(NullPointerException.class, () -> Prop.read(Map.of("id", "a")));
  }
}
