package ro.nibiru.core.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class IdsTest {

    @ParameterizedTest
    @ValueSource(strings = {"arena", "foodcourt", "beach-please", "food_court", "a", "z9", "stage-1", "0"})
    void acceptsKebabAndSnakeCase(String id) {
        assertTrue(Ids.isValid(id));
        assertEquals(id, Ids.require(id, "zone"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Arena", "beach please", "-arena", "arena-", "_x", "x_", "é", "a.b", "a/b"})
    void rejectsEverythingElse(String id) {
        assertFalse(Ids.isValid(id));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Ids.require(id, "zone"));
        assertTrue(e.getMessage().contains("zone"));
    }

    @Test
    void lengthLimit() {
        assertTrue(Ids.isValid("a".repeat(64)));
        assertFalse(Ids.isValid("a".repeat(65)));
        assertFalse(Ids.isValid(null));
    }

    @Test
    void normalizeTrimsAndLowercases() {
        assertEquals(Optional.of("arena"), Ids.normalize("  ARENA "));
        assertEquals(Optional.empty(), Ids.normalize("beach please"));
        assertEquals(Optional.empty(), Ids.normalize(null));
    }

    @Test
    void slugify() {
        assertEquals("beach-please", Ids.slugify("Beach, Please!"));
        assertEquals("food-corner-12", Ids.slugify("  Food Corner #12 "));
        assertEquals("", Ids.slugify("!!!"));
        assertEquals(64, Ids.slugify("x".repeat(100)).length());
        assertTrue(Ids.isValid(Ids.slugify("--Stage__")));
    }

    @Test
    void keysAllowDots() {
        assertTrue(Ids.isValidKey("events.show_start"));
        assertTrue(Ids.isValidKey("stats.shows-seen"));
        assertFalse(Ids.isValidKey("events."));
        assertFalse(Ids.isValidKey("Events.start"));
        assertThrows(IllegalArgumentException.class, () -> Ids.requireKey("a b", "event"));
    }
}
