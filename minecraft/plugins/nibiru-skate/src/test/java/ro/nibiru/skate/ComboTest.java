package ro.nibiru.skate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ComboTest {

    @Test
    void differentTricksMultiply() {
        Combo c = new Combo();
        c.add("Kickflip", 250);
        c.add("50-50", 150);
        c.hold(100);
        assertEquals(500, c.points());
        assertEquals(2, c.multiplier());
        assertEquals(1000, c.score());
        assertEquals("Kickflip + 50-50", c.text(3));
    }

    @Test
    void repeatsPayLessAndDoNotMultiply() {
        Combo c = new Combo();
        c.add("Kickflip", 240);
        c.add("Kickflip", 240);
        c.add("Kickflip", 240);
        assertEquals(240 + 120 + 80, c.points());
        assertEquals(1, c.multiplier());
    }

    @Test
    void banksOnlyAfterACleanRoll() {
        Combo c = new Combo();
        c.add("Ollie", 100);
        assertEquals(0, c.tick(1, true));
        assertEquals(0, c.tick(1, false), "another trick started: the chain goes on");
        assertEquals(0, c.tick(1, true));
        assertEquals(100, c.tick(.2, true));
        assertTrue(c.empty());
        assertEquals(0, c.tick(5, true));
    }

    @Test
    void aBailLosesEverything() {
        Combo c = new Combo();
        c.add("Indy", 150);
        assertEquals(150, c.lose());
        assertEquals(0, c.tick(5, true));
    }
}
