package ro.nibiru.core.api;

import org.junit.jupiter.api.Test;
import ro.nibiru.core.api.brand.Brand;
import ro.nibiru.core.api.point.Point;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class BrandPointModelTest {

    @Test
    void brandColourIsNormalised() {
        assertEquals("#FF4FD8", new Brand("nibiru", "NIBIRU", "ff4fd8", null).color());
        assertEquals("#00C2A8", new Brand("beach-please", null, " #00c2a8 ", "").color());
        assertEquals(0xFF4FD8, new Brand("nibiru", "NIBIRU", "#FF4FD8", null).rgb());
        assertNull(new Brand("x", "X", "#000000", "").logo());
        assertEquals("x", new Brand("x", " ", "#000000", null).name());
    }

    @Test
    void brandRejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> new Brand("x", "X", "#FFF", null));
        assertThrows(IllegalArgumentException.class, () -> new Brand("x", "X", "pink", null));
        assertThrows(IllegalArgumentException.class, () -> new Brand("X Y", "X", "#FFFFFF", null));
    }

    @Test
    void pointValidation() {
        Point p = new Point("arena", "world", 0.5, 81, 60.5, 180, 10, null, null);
        assertEquals("?", p.createdBy());
        assertEquals(Instant.EPOCH, p.updatedAt());
        assertEquals(0, p.blockX());
        assertEquals(-1, new Point("x", "world", -0.5, 0, 0, 0, 0, "a", Instant.EPOCH).blockX());
        assertThrows(IllegalArgumentException.class, () -> new Point("Bad Id", "world", 0, 0, 0, 0, 0, "a", null));
        assertThrows(IllegalArgumentException.class, () -> new Point("x", "", 0, 0, 0, 0, 0, "a", null));
        assertThrows(IllegalArgumentException.class, () -> new Point("x", "world", Double.NaN, 0, 0, 0, 0, "a", null));
    }
}
