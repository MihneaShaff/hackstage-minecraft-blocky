package ro.nibiru.events.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;

class PatternsTest {

    private static final List<Integer> SIX = List.of(1, 2, 3, 4, 5, 6);

    private static List<List<Integer>> steps(String pattern, int count) {
        List<List<Integer>> out = new ArrayList<>();
        for (int step = 0; step < count; step++) {
            out.add(Patterns.select(SIX, pattern, step));
        }
        return out;
    }

    @Test
    void chaseAndBounce() {
        assertEquals(List.of(List.of(1), List.of(2), List.of(3), List.of(4), List.of(5), List.of(6), List.of(1)), steps("chase", 7));
        assertEquals(List.of(List.of(6), List.of(5)), steps("chase-back", 2));
        assertEquals(List.of(List.of(1), List.of(2), List.of(3), List.of(4), List.of(5), List.of(6), List.of(5), List.of(4),
                List.of(3), List.of(2), List.of(1)), steps("bounce", 11));
    }

    @Test
    void symmetricPatterns() {
        assertEquals(List.of(List.of(3, 4), List.of(2, 5), List.of(1, 6), List.of(3, 4)), steps("inside-out", 4));
        assertEquals(List.of(List.of(1, 6), List.of(2, 5), List.of(3, 4)), steps("outside-in", 3));
        assertEquals(List.of(List.of(3), List.of(2, 4), List.of(1, 5)),
                List.of(Patterns.select(List.of(1, 2, 3, 4, 5), "inside-out", 0),
                        Patterns.select(List.of(1, 2, 3, 4, 5), "inside-out", 1),
                        Patterns.select(List.of(1, 2, 3, 4, 5), "inside-out", 2)));
    }

    @Test
    void alternateHalvesAllRandom() {
        assertEquals(List.of(List.of(1, 3, 5), List.of(2, 4, 6)), steps("alternate", 2));
        assertEquals(List.of(List.of(1, 2, 3), List.of(4, 5, 6)), steps("halves", 2));
        assertEquals(SIX, Patterns.select(SIX, "all", 3));
        assertEquals(Patterns.select(SIX, "random", 5), Patterns.select(SIX, "random", 5), "random e determinist");
        assertThrows(IllegalArgumentException.class, () -> Patterns.select(SIX, "zigzag", 0));
    }

    @Test
    void offsetFollowsTheAnchorFacing() {
        // Ancora cu fata spre nord (yaw 180): "dreapta" e +X, "inainte" e -Z (spre public).
        Location anchor = new Location(null, 10, 80, 100, 180, 0);
        Location placed = SimpleFixtureService.offset(anchor, new double[] {5, 2, 3});
        assertEquals(15, placed.getX(), 1e-9);
        assertEquals(82, placed.getY(), 1e-9);
        assertEquals(97, placed.getZ(), 1e-9);

        // Aceeasi ancora rotita spre sud (yaw 0): totul se oglindeste.
        Location south = SimpleFixtureService.offset(new Location(null, 10, 80, 100, 0, 0), new double[] {5, 0, 3});
        assertEquals(5, south.getX(), 1e-9);
        assertEquals(103, south.getZ(), 1e-9);
    }
}
