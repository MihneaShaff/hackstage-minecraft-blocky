package ro.nibiru.events.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.api.music.BeatGrid;

class BeatGridTest {

    private final BeatGrid grid = new BeatGrid(128, 250, 4, Map.of("drop", 17));

    @Test
    void beatAt128BpmIs468Ms() {
        assertEquals(468.75, grid.beatMillis(), 1e-9);
        assertEquals(1875.0, grid.barMillis(), 1e-9);
    }

    @Test
    void positionsCountFromOneLikeADaw() {
        assertEquals(250.0, grid.millisAt("1"), 1e-9, "bara 1 = offset-ul");
        assertEquals(250.0 + 468.75, grid.millisAt("1.2"), 1e-9);
        assertEquals(250.0 + 468.75 / 4 * 2, grid.millisAt("1.1.3"), 1e-9, "a treia saisprezecime");
        assertEquals(250.0 + 16 * 1875.0, grid.millisAt("17.1"), 1e-9);
    }

    @Test
    void sectionsAreRelative() {
        assertEquals(grid.millisAt("17.1"), grid.millisAt("drop"), 1e-9);
        assertEquals(grid.millisAt("18.3"), grid.millisAt("drop 2.3"), 1e-9);
        assertEquals(grid.millisAt("18.3.2"), grid.millisAt("DROP 2.3.2"), 1e-9);
    }

    @Test
    void invalidPositionsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> grid.millisAt("1.5"), "doar 4 beat-uri in 4/4");
        assertThrows(IllegalArgumentException.class, () -> grid.millisAt("0.1"));
        assertThrows(IllegalArgumentException.class, () -> grid.millisAt("chorus 1.1"));
        assertThrows(IllegalArgumentException.class, () -> grid.millisAt("1.1.5"));
    }
}
