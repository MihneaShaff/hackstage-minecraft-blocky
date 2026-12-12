package ro.nibiru.events.fixture;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BurstTest {
    @Test void expandsThenFallsAndFades() {
        for (String id : "peony chrysanthemum willow crossette ring heart".split(" ")) {
            Burst b = Burst.of(id, 34);
            assertEquals(id, b.sprite());
            assertTrue(b.at(0).width() < 3);
            assertEquals(34, b.at(b.ticks()/2).width(), .001);
            for (int t=1; t<=b.ticks(); t++) {
                assertTrue(b.at(t).drop() >= b.at(t-1).drop());
                assertTrue(b.at(t).brightness() <= b.at(t-1).brightness());
            }
            assertEquals(0, b.at(b.ticks()).brightness());
            assertEquals(id.equals("willow") ? 13 : 5, b.at(b.ticks()).drop());
        }
        assertEquals(20, Burst.of("ring", 1).diameter());
        assertEquals(40, Burst.of("ring", 80).diameter());
        assertEquals(34, Burst.of("heart", Double.NaN).diameter());
    }
}
