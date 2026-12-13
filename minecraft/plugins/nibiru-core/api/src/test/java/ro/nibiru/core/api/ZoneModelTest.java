package ro.nibiru.core.api;

import org.junit.jupiter.api.Test;
import ro.nibiru.core.api.zone.Cuboid;
import ro.nibiru.core.api.zone.Zone;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ZoneModelTest {

    @Test
    void cuboidNormalisesCornersAndIsInclusive() {
        Cuboid c = Cuboid.of(10, 90, -5, 0, 80, 5);
        assertEquals(new Cuboid(0, 80, -5, 10, 90, 5), c);
        assertTrue(c.contains(0, 80, -5));
        assertTrue(c.contains(10, 90, 5));
        assertFalse(c.contains(11, 90, 5));
        assertTrue(c.contains(10.99, 90.5, 5.2));
        assertFalse(c.contains(-0.01, 85, 0));
        assertEquals(11L * 11 * 11, c.volume());
    }

    @Test
    void cuboidIntersects() {
        Cuboid a = Cuboid.of(0, 0, 0, 10, 10, 10);
        assertTrue(a.intersects(Cuboid.of(10, 10, 10, 20, 20, 20)));
        assertFalse(a.intersects(Cuboid.of(11, 0, 0, 20, 10, 10)));
    }

    @Test
    void zoneValidatesIdsAndNormalisesTags() {
        Zone z = new Zone("arena", "", "world", Cuboid.of(0, 0, 0, 1, 1, 1), Set.of("Stage", "music"), "", 0);
        assertEquals("arena", z.name());
        assertEquals(Set.of("stage", "music"), z.tags());
        assertNull(z.brand());
        assertTrue(z.brandId().isEmpty());
        assertTrue(z.contains("world", 1, 1, 1));
        assertFalse(z.contains("world_nether", 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> Zone.of("Arena A", "x", "world", Cuboid.of(0, 0, 0, 1, 1, 1)));
        assertThrows(IllegalArgumentException.class, () -> z.withTags(Set.of("bad tag")));
        assertThrows(IllegalArgumentException.class, () -> z.withBrand("Bad Brand"));
        assertThrows(IllegalArgumentException.class, () -> Zone.of("arena", "x", " ", Cuboid.of(0, 0, 0, 1, 1, 1)));
    }

    @Test
    void withersKeepOtherFields() {
        Zone z = Zone.of("arena", "Arena", "world", Cuboid.of(0, 0, 0, 1, 1, 1)).withBrand("beach-please").withPriority(5);
        Zone renamed = z.withName("Arena A");
        assertEquals("beach-please", renamed.brand());
        assertEquals(5, renamed.priority());
        assertEquals("Arena A", renamed.name());
    }
}
