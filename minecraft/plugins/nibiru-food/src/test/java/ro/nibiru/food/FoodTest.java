package ro.nibiru.food;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class FoodTest {
    private static final List<String> TEN = List.of("minedonalds", "kmc", "burger_king_kong", "pizza_hat", "subwai", "taco_bloc",
            "starbarks", "dunkin_donkey", "springtimid", "saorma_cosmica");

    static Menu menu() {
        return Menu.parse(YamlConfiguration.loadConfiguration(new InputStreamReader(FoodTest.class.getResourceAsStream("/food.yml"))));
    }

    @Test
    void tenRestaurantsWithEnoughToEat() {
        var menu = menu();
        assertEquals(TEN, List.copyOf(menu.restaurants().keySet()));
        var old = List.of("burger", "pizza", "langos", "kurtos", "gelato", "lemonade", "smoothie", "coffee", "garden", "kiosk", "locator", "tray");
        menu.restaurants().values().forEach(r -> {
            assertTrue(r.dishes().size() >= 6, r.id());
            assertTrue(r.lines().size() >= 3, r.id());
            r.dishes().forEach(d -> assertFalse(old.contains(d.id()), "model id taken: food_" + d.id()));
        });
    }

    @Test
    void textsFollowTheHouseRules() throws Exception {
        String all = new String(FoodTest.class.getResourceAsStream("/food.yml").readAllBytes(), "UTF-8");
        assertTrue(all.chars().allMatch(c -> c < 128), "no diacritics");
        for (String word : List.of("festival", "nibiru ", "beach, please", "bere ", "vin ", "vodka"))
            assertFalse(all.lines().filter(l -> !l.startsWith("#")).anyMatch(l -> l.toLowerCase().contains(word)), word);
    }

    @Test
    void everyDishHasItsPictures() {
        var root = java.nio.file.Path.of("src/main/resources/pack/assets");
        menu().restaurants().values().forEach(r -> r.dishes().forEach(d -> {
            for (String f : List.of("nibiru/items/food10/" + d.id() + ".json",
                    "nibiru/textures/item/food10/" + d.id() + ".png", "food10/textures/cards/food_" + d.id() + ".png"))
                assertTrue(java.nio.file.Files.exists(root.resolve(f)), f);
        }));
    }

    /** The boulevard as it is built: every restaurant of the menu is open and every tray lies on its table. */
    @Test
    void theRealLayoutFitsTheMenu() throws Exception {
        Layout real;
        try (var in = java.nio.file.Files.newBufferedReader(java.nio.file.Path.of("../../layouts/food.json"))) {
            real = Layout.parse(in);
        }
        for (String id : menu().restaurants().keySet()) {
            var site = real.sites().get(id);
            assertNotNull(site, id);
            assertTrue(site.open(), id + " " + site.missing());
            for (var t : site.tables()) for (var s : t.seats()) {
                double a = Math.toRadians(s.yaw());
                double ahead = -(t.at().x() - s.x()) * Math.sin(a) + (t.at().z() - s.z()) * Math.cos(a);
                assertTrue(ahead > .4, id + " table " + t.number() + ": a seat looks away");
            }
        }
    }

    @Test
    void namesCanBeReadOnDark() {
        for (var r : menu().restaurants().values()) {
            int c = Integer.parseInt(r.ink().substring(1), 16);
            assertTrue(.3 * (c >> 16) + .59 * (c >> 8 & 255) + .11 * (c & 255) >= 129, r.id() + " " + r.ink());
        }
        assertEquals("#ffc72c", menu().restaurants().get("minedonalds").ink());
    }

    @Test
    void specialIsCheaperAndChangesDaily() {
        var menu = menu();
        var r = menu.restaurants().get("minedonalds");
        var seen = new HashSet<String>();
        for (int day = 0; day < r.dishes().size(); day++) seen.add(r.special(20000 + day).id());
        assertEquals(r.dishes().size(), seen.size());
        var cub = r.dishes().getFirst();
        assertEquals(14, menu.price(cub, List.of(), false));
        assertEquals(10, menu.price(cub, List.of(), true));
        assertEquals(10 + 2, menu.price(cub, List.of(menu.extras().get("branza")), true));
    }

    @Test
    void orderGoesOneWay() {
        var r = menu().restaurants().get("kmc");
        var o = new Order(7, r, null, "", List.of(), 0, false, 100, 110);
        assertEquals(.5, o.cooked(105), 1e-9);
        assertTrue(o.owed());
        assertFalse(o.to(Order.Step.SERVED), "not before it is cooked");
        assertTrue(o.to(Order.Step.READY));
        assertTrue(o.to(Order.Step.SERVING));
        assertTrue(o.to(Order.Step.READY), "the waiter came back");
        assertTrue(o.to(Order.Step.SERVED));
        assertFalse(o.owed(), "no refund after the food arrived");
        assertFalse(o.to(Order.Step.SERVING));
        assertTrue(o.to(Order.Step.CLEARING));
        assertTrue(o.to(Order.Step.CLOSED));
        for (var s : Order.Step.values()) assertFalse(o.to(s));
    }

    @Test
    void layoutReadsTheContract() {
        var layout = Layout.parse(new InputStreamReader(FoodTest.class.getResourceAsStream("/test-layout.json")));
        var site = layout.sites().get("minedonalds");
        assertTrue(site.missing().isEmpty(), site.missing().toString());
        assertEquals(3, site.kiosks().size());
        assertEquals(12, site.tables().size());
        assertEquals(Layout.Area.INSIDE, site.tables().getFirst().area());
        assertEquals(Layout.Area.TERRACE, Layout.Area.of(50));
        assertEquals(Layout.Area.ROOF, Layout.Area.of(103));
        var south = new Layout.Spot(0, 0, 0, 0).forward(1);
        assertEquals(1, south.z(), 1e-9);
        assertEquals(-1, new Layout.Spot(0, 0, 0, 90).forward(1).x(), 1e-9);
        assertEquals(90, new Layout.Spot(0, 0, 0, 0).towards(-5, 0), 1e-6);
    }

    // ------------------------------------------------------------------ routes

    private static final double[][] FULL = {{0, 0, 0, 1, 1, 1}}, FENCE = {{.375, 0, .375, .625, 1.5, .625}},
            STAIR = {{0, 0, 0, 1, .5, 1}, {.5, .5, 0, 1, 1, 1}}, RAIL = {{0, 0, 0, .19, 1, 1}};
    private static final Grid.Cost FREE = (x, h, z) -> 0;

    private final Map<List<Integer>, double[][]> blocks = new HashMap<>();
    private final HashSet<List<Integer>> stairs = new HashSet<>();

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, double[][] shape) {
        for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) {
            if (shape == null) blocks.remove(Arrays.asList(x, y, z));
            else blocks.put(Arrays.asList(x, y, z), shape);
        }
    }

    private List<double[]> path(double[] a, double[] b, double reach, Grid.Cost cost) {
        return new Grid(Grid.of(blocks, stairs)).path(a, b, reach, cost);
    }

    @Test
    void walksAroundAWallAndNotThroughIt() {
        fill(0, 0, 0, 10, 0, 10, FULL);
        fill(5, 1, 0, 5, 3, 8, FULL);
        var way = path(new double[]{1.5, 1, 1.5}, new double[]{9.5, 1, 1.5}, 0, FREE);
        assertNotNull(way);
        assertTrue(way.stream().anyMatch(p -> p[2] > 9), "through the gap");
        fill(5, 1, 9, 5, 3, 10, FENCE);
        assertNull(path(new double[]{1.5, 1, 1.5}, new double[]{9.5, 1, 1.5}, 0, FREE), "a fence closes it");
    }

    @Test
    void climbsStairsToTheRoofButNoWholeBlocks() {
        fill(0, 0, 0, 12, 0, 4, FULL);
        for (int i = 0; i < 4; i++) {
            fill(3 + i, 1, 0, 3 + i, i, 4, FULL);
            fill(3 + i, 1 + i, 0, 3 + i, 1 + i, 4, STAIR);
            for (int z = 0; z <= 4; z++) stairs.add(Arrays.asList(3 + i, 1 + i, z));
        }
        fill(7, 4, 0, 12, 4, 4, FULL);
        var way = path(new double[]{.5, 1, 2.5}, new double[]{11.5, 5, 2.5}, 0, FREE);
        assertNotNull(way);
        assertEquals(5, way.getLast()[1], 1e-9);
        assertNotNull(path(new double[]{11.5, 5, 2.5}, new double[]{.5, 1, 2.5}, 0, FREE), "and down again");
        stairs.clear();
        fill(3, 1, 0, 6, 4, 4, null);
        fill(5, 1, 0, 6, 1, 4, FULL);
        assertNull(path(new double[]{.5, 1, 2.5}, new double[]{11.5, 5, 2.5}, 0, FREE));
    }

    @Test
    void railingsOnTheEdgeAreWallsAndPeopleAreNot() {
        fill(0, 0, 0, 6, 0, 2, FULL);
        Grid.Cost crowd = (x, h, z) -> x == 3 && z != 2 ? 6 : 0;
        var way = path(new double[]{.5, 1, .5}, new double[]{6.5, 1, .5}, 0, crowd);
        assertTrue(way.stream().anyMatch(p -> p[2] > 2), "around people when there is room");
        assertNotNull(path(new double[]{.5, 1, .5}, new double[]{6.5, 1, .5}, 0, (x, h, z) -> x == 3 ? 6 : 0), "past them when there is none");
        fill(3, 1, 0, 3, 1, 2, RAIL);
        assertNull(path(new double[]{.5, 1, .5}, new double[]{6.5, 1, .5}, 0, FREE));
    }

    @Test
    void stopsNextToATableNeverOnAChair() {
        fill(0, 0, 0, 8, 0, 8, FULL);
        fill(4, 1, 4, 4, 1, 4, FULL);
        Grid.Cost chairs = (x, h, z) -> z == 4 && (x == 3 || x == 5) || x == 4 && z == 4 ? Double.POSITIVE_INFINITY : 0;
        var way = path(new double[]{.5, 1, 4.5}, new double[]{4.5, 1, 4.5}, 1.5, chairs);
        var end = way.getLast();
        assertTrue(Math.hypot(end[0] - 4.5, end[2] - 4.5) <= 1.5);
        assertNotEquals(4.5, end[2], 1e-9);
        var off = new Grid(Grid.of(blocks, stairs)).beside(new double[]{3.5, 1, 4.5}, chairs);
        assertTrue(Math.hypot(off[0] - 3.5, off[2] - 4.5) <= 1.5);
    }

    @Test
    void longWaysStayCheap() {
        fill(0, 0, 0, 60, 0, 60, FULL);
        for (int x = 2; x < 60; x += 4) fill(x, 1, x % 8 == 2 ? 0 : 1, x, 2, x % 8 == 2 ? 59 : 60, FULL);
        long t = System.nanoTime();
        assertNotNull(path(new double[]{.5, 1, .5}, new double[]{60.5, 1, 60.5}, 0, FREE));
        assertTrue(System.nanoTime() - t < 2e9);
    }

    @Test
    void coffeeShopNames() {
        for (String name : new ArrayList<>(List.of("Vlad", "Ion", "x_1", "MihneaShaff", "Ana"))) {
            String wrong = Look.misspell(name);
            assertFalse(wrong.isBlank());
            assertNotEquals(name, wrong);
        }
    }
}
