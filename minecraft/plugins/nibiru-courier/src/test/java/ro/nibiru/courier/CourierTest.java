package ro.nibiru.courier;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.core.api.path.Route;
import ro.nibiru.core.api.path.RoutePoint;
import ro.nibiru.courier.Config.Address;
import ro.nibiru.courier.Config.TourType;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CourierTest {

    private static final YamlConfiguration YAML = YamlConfiguration.loadConfiguration(new InputStreamReader(
            CourierTest.class.getResourceAsStream("/courier.yml"), StandardCharsets.UTF_8));
    private static final Config CONFIG = Config.read(YAML);

    @Test
    void theShippedFileIsComplete() {
        assertEquals(List.of(), CONFIG.problems());
        assertTrue(CONFIG.addresses().size() >= 25, "addresses: " + CONFIG.addresses().size());
        assertEquals(Set.of("easy", "normal", "express", "fragile"), CONFIG.tours().keySet());
        assertEquals(1, CONFIG.tours().get("easy").parcels());
        assertEquals(3, CONFIG.tours().get("normal").parcels());
        assertEquals(5, CONFIG.tours().get("express").parcels());
        assertTrue(CONFIG.tours().get("express").express());
        assertEquals(CONFIG.addresses().size(), new HashSet<>(CONFIG.addresses().values().stream().map(Address::name).toList()).size());
    }

    @Test
    void textsFollowTheHouseRules() {
        for (String key : YAML.getKeys(true)) {
            if (YAML.isConfigurationSection(key)) continue;
            String v = String.valueOf(YAML.get(key));
            assertTrue(v.chars().allMatch(c -> c < 128), "no diacritics: " + key + ": " + v);
            assertFalse(v.matches("(?is).*(festival|nibiru|beach, please).*"), key + ": " + v);
        }
        for (Address a : CONFIG.addresses().values())
            for (String line : List.of(a.call(), a.thanks(), a.late())) assertTrue(line.length() <= 62, a.id() + ": " + line);
    }

    @Test
    void toursVisitDifferentPeopleAndAvoidRecentOnes() {
        TourType express = CONFIG.tours().get("express");
        Set<String> recent = Set.of("costel", "rodica");
        for (int seed = 0; seed < 200; seed++) {
            List<Address> stops = Planner.pick(express, CONFIG.depot().at(), CONFIG.addresses().values(), recent, new Random(seed));
            assertEquals(5, new HashSet<>(stops).size());
            assertTrue(stops.stream().noneMatch(a -> recent.contains(a.id())));
        }
        assertEquals(1, Planner.pick(express, CONFIG.depot().at(), List.of(CONFIG.addresses().get("costel")), Set.of(), new Random(1)).size());
    }

    @Test
    void toursStayInTheirRange() {
        TourType easy = CONFIG.tours().get("easy");
        for (int seed = 0; seed < 100; seed++) {
            Address a = Planner.pick(easy, CONFIG.depot().at(), CONFIG.addresses().values(), Set.of(), new Random(seed)).getFirst();
            double d = Planner.distance(CONFIG.depot().at(), a.at());
            assertTrue(d >= easy.near() - 15 && d <= easy.far() + 15, a.id() + " at " + d);
        }
    }

    @Test
    void speedPaysAndTeleportsDont() {
        TourType t = new TourType("t", "T", "", 3, 0, 0, 4, 5, 2, 1, "small", 0, 0, 0);
        Pay quick = new Pay(t, 5, 3);
        for (int i = 0; i < 3; i++) assertEquals(2, quick.deliver(100, 20));
        assertEquals(3 * 4 + 5 + 3 * 2 + (0 + 1 + 2), quick.total());
        assertEquals(t.most(3), quick.total());

        Pay slow = new Pay(t, 5, 3);
        assertEquals(0, slow.deliver(100, 60));
        assertEquals(1, slow.deliver(100, 34));
        assertEquals(0, slow.combo);
        assertEquals(2 * 4 + 1, slow.total(), "no bonus for an unfinished tour");

        Pay teleport = new Pay(t, 5, 3);
        teleport.deliver(100, 10);
        assertTrue(teleport.cancelBonus());
        assertFalse(teleport.cancelBonus());
        teleport.deliver(100, 1);
        teleport.deliver(100, 1);
        assertEquals(3 * 4 + 5, teleport.total());
    }

    @Test
    void theListOfTheDayKeepsTheBestOfEachAndStartsOverAtMidnight(@TempDir Path dir) throws Exception {
        LocalDate day = LocalDate.of(2026, 12, 13);
        Best best = new Best(dir.resolve("best.yml"), 2, day);
        assertEquals(1, best.add("easy", new Best.Entry("a", "Ana", 30, 100), day));
        assertEquals(1, best.add("easy", new Best.Entry("b", "Bob", 25, 100), day));
        assertEquals(0, best.add("easy", new Best.Entry("b", "Bob", 40, 100), day), "slower than before");
        assertEquals(0, best.add("easy", new Best.Entry("c", "Cip", 90, 100), day), "not among the best");
        Best again = new Best(dir.resolve("best.yml"), 2, day);
        assertEquals(List.of("Bob", "Ana"), again.of("easy", day).stream().map(Best.Entry::name).toList());
        assertEquals(List.of(), again.of("easy", day.plusDays(1)));
    }

    @Test
    void theFloorBelowIsNotTheWay() {
        Route r = new Route(Route.Status.FOUND, List.of(new RoutePoint(0, 80, 0, 0), new RoutePoint(20, 80, 0, 20)), 20, Duration.ZERO);
        assertTrue(Tours.on(r, r.nearest(5, 81.25, 1), 81.25), "a jump");
        assertTrue(Tours.on(r, r.nearest(5, 80, 4), 80), "a little aside");
        assertFalse(Tours.on(r, r.nearest(5, 84, 0), 84), "upstairs");
        assertFalse(Tours.on(r, r.nearest(5, 80, 6), 80), "astray");
    }

    @Test
    void sparksTurnAtCorners() {
        // 5 blocks east, then 5 south, then a step up.
        Route r = new Route(Route.Status.FOUND, List.of(new RoutePoint(0, 80, 0, 0), new RoutePoint(5, 80, 0, 5),
                new RoutePoint(5, 80, 5, 10), new RoutePoint(5, 81, 5.5, 11.1)), 11.1, Duration.ZERO);
        List<Trail.Piece> pieces = Trail.pieces(r, 0);
        assertFalse(pieces.isEmpty());
        for (int i = 0; i < pieces.size(); i++) {
            RoutePoint a = pieces.get(i).from(), b = pieces.get(i).to();
            assertTrue(a.z() == 0 && b.z() == 0 || a.x() == 5 && b.x() == 5, "cuts the corner: " + a + " " + b);
            assertTrue(a.y() == b.y() || a.z() >= 5, "cuts the step");
            if (i > 0) assertEquals(pieces.get(i - 1).to().at(), a.at(), 0.1);
        }
        assertEquals(11.1, pieces.getLast().to().at(), 0.1);
    }
}
