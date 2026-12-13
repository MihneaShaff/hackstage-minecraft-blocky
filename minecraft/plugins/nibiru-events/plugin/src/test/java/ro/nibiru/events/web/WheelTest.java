package ro.nibiru.events.web;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** The shipped wheel.yml: prizes, odds that add up, daily stock falling back, voucher codes. */
class WheelTest {
    private static Wheel shipped() throws Exception {
        var yaml = new YamlConfiguration();
        try (var in = WheelTest.class.getResourceAsStream("/wheel.yml")) {
            yaml.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return Wheel.load(yaml);
    }

    @Test void shippedWheelHasTheAskedPrizes() throws Exception {
        Wheel w = shipped();
        assertEquals(10, w.segments().size());
        var titles = w.segments().stream().map(Wheel.Segment::title).toList();
        assertTrue(titles.contains("4 bilete gratis pe Promenada NEBUNIRU"));
        assertTrue(titles.contains("20% reducere la biletele de concert"));
        assertTrue(titles.contains("30% reducere la biletul NEBUNIRU"));
        assertTrue(titles.contains("Bilet gratis la NEBUNIRU"));
        double sum = 0;
        for (int i = 0; i < w.segments().size(); i++) sum += w.chance(i);
        assertEquals(100, sum, .05);
        for (var s : w.segments()) {
            assertTrue(s.title().chars().allMatch(c -> c < 128), "no diacritics: " + s.title());
            assertTrue(s.description().chars().allMatch(c -> c < 128), "no diacritics: " + s.description());
            assertTrue(s.color().matches("#[0-9a-fA-F]{6}"), s.color());
        }
        assertEquals(50, w.cost());
        assertEquals(5, w.dailySpins());
    }

    @Test void drawsFollowTheWeights() throws Exception {
        Wheel w = shipped();
        Random r = new Random(7);
        int[] hits = new int[w.segments().size()];
        int n = 200_000;
        for (int i = 0; i < n; i++) hits[w.draw(r.nextDouble(), id -> 0)]++;
        for (int i = 0; i < hits.length; i++)
            assertEquals(w.chance(i), hits[i] * 100.0 / n, .4, w.segments().get(i).id());
        assertEquals(0, w.draw(0, id -> 0));
        assertEquals(w.segments().size() - 1, w.draw(.999999, id -> 0));
    }

    @Test void prizeOutOfStockGivesTheFallback() throws Exception {
        Wheel w = shipped();
        int fallback = -1;
        for (int i = 0; i < w.segments().size(); i++) if (w.segments().get(i).id().equals("d10")) fallback = i;
        Map<String, Integer> given = new HashMap<>(Map.of("promenada4", 2));
        assertEquals(fallback, w.draw(0, id -> given.getOrDefault(id, 0)), "promenada4 has a stock of 2 a day");
        given.put("promenada4", 1);
        assertEquals(0, w.draw(0, id -> given.getOrDefault(id, 0)));
    }

    @Test void codesAreReadable() {
        var random = new SecureRandom();
        for (int i = 0; i < 500; i++) assertTrue(Wheel.code(random).matches("NBR-[2-9A-HJKMNP-Z]{4}-[2-9A-HJKMNP-Z]{4}"));
    }

    @Test void badConfigIsRefused() {
        var yaml = new YamlConfiguration();
        yaml.set("fallback", "x");
        yaml.set("segments", java.util.List.of(Map.of("id", "a", "weight", 1), Map.of("id", "a", "weight", 1)));
        assertThrows(IllegalArgumentException.class, () -> Wheel.load(yaml));
    }
}
