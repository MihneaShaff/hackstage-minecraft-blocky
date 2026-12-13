package ro.nibiru.events.grounds;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GroundsTest {
    private static final double DT = .025;

    private static int run(Ball ball, double seconds) {
        for (double t = 0; t < seconds; t += DT) {
            int goal = ball.step(DT);
            if (goal != 0) return goal;
        }
        return 0;
    }

    @Test
    void aShotAlongTheAxisScoresInTheRightGoal() {
        var ball = new Ball();
        ball.kick(-90, false, false);          // yaw -90 faces +X (east)
        assertTrue(ball.vx > 16);
        assertEquals(1, run(ball, 3));
        var other = new Ball();
        other.kick(90, false, false);
        assertEquals(-1, run(other, 3));
    }

    @Test
    void frictionStopsARollingBall() {
        var ball = new Ball();
        ball.kick(0, false, true);             // a gentle tap towards +Z, along the goal line
        assertEquals(0, run(ball, 12));
        assertTrue(ball.resting(), "the ball comes to rest");
        assertTrue(Math.abs(ball.z) <= Ball.SIDE);
    }

    @Test
    void theBoardsBounceTheBallBack() {
        var ball = new Ball();
        ball.z = 6;
        ball.vz = 10;
        ball.step(.2);
        assertTrue(ball.vz < 0, "bounced off the side board");
        assertTrue(ball.z <= Ball.SIDE);
        var wide = new Ball();
        wide.z = 5;                            // outside the goal mouth
        wide.x = 11.8;
        wide.vx = 10;
        assertEquals(0, wide.step(.05));
        assertTrue(wide.vx < 0, "bounced off the end line");
        assertTrue(wide.x < Ball.LINE);
    }

    @Test
    void aHighChipClearsTheCrossbar() {
        var ball = new Ball();
        ball.x = 11.5;
        ball.y = 3.5;
        ball.vx = 8;
        ball.vy = 4;
        assertEquals(0, ball.step(.1), "over the bar is no goal");
        var low = new Ball();
        low.x = 11.5;
        low.vx = 8;
        assertEquals(1, low.step(.1));
    }

    @Test
    void aChipLeavesTheGroundAndLands() {
        var ball = new Ball();
        ball.kick(0, true, false);
        double top = 0;
        for (int i = 0; i < 40; i++) {
            ball.step(DT);
            top = Math.max(top, ball.y);
        }
        assertTrue(top > 1, "chip height " + top);
        run(ball, 10);
        assertEquals(Ball.RADIUS, ball.y, 1e-9);
    }

    @Test
    void walkingDirectionBecomesAYaw() {
        assertTrue(Ball.walkingInto(.1, .1, .2, .5));
        assertFalse(Ball.walkingInto(-.1, -.1, .2, .5));
        assertFalse(Ball.walkingInto(0, 0, .2, .5));
        assertEquals(0, Ball.yaw(0, 1), 1e-9);      // south
        assertEquals(-90, Ball.yaw(1, 0), 1e-9);    // east
        assertEquals(90, Ball.yaw(-1, 0), 1e-9);    // west
    }

    @Test
    void footballFillsOnlyAnUnoccupiedSide() {
        assertEquals(0,Ball.missingSide(false,false));
        assertEquals(1,Ball.missingSide(true,false));
        assertEquals(-1,Ball.missingSide(false,true));
        assertEquals(0,Ball.missingSide(true,true));
    }

    @Test
    void basketTiming() {
        assertEquals(0, Ball.power(0), 1e-9);
        assertEquals(1, Ball.power(1000), 1e-9);
        assertEquals(.5, Ball.power(1500), 1e-9);
        assertEquals(3, Ball.basket(.99, .5, 8));   // far shot, right power: three points
        assertEquals(2, Ball.basket(.99, .3, 5));
        assertEquals(0, Ball.basket(.9, .5, 8));    // bad aim
        assertEquals(0, Ball.basket(.99, .9, 5));   // too strong
    }

    @Test
    void aNewDayDoesNotCancelTheCooldown(@TempDir Path dir) throws Exception {
        var limits = new Limit(dir.resolve("limits.yml").toFile(), ZoneId.of("Europe/Bucharest"));
        var player = UUID.randomUUID();
        Instant late = Instant.parse("2026-07-10T20:59:55Z");
        limits.mark("padel", player, late);
        assertFalse(limits.available("padel", player, late.plusSeconds(599), 1, 600));
        assertTrue(limits.available("padel", player, late.plusSeconds(600), 1, 600));
    }

    @Test
    void menuRowsParse() {
        var item = MenuItem.parse("coffee | Cafea | 10 lei");
        assertEquals("coffee", item.id());
        assertEquals("Cafea", item.name());
        assertEquals(10, item.price());
        assertTrue(item.drink());
        assertEquals("Cafea • 10 lei", item.caption());
        assertFalse(MenuItem.parse("burger|Burger|28 lei").drink());
        for (String bad : new String[]{"beer | Bere | 12 lei", "burger | Burger | 0 lei", "burger | Burger | 28 euro",
                "burger | Burger", "burger |  | 28 lei", "pizza | Pizzaă | 18 lei", "pizza | Pizza | 1000 lei"})
            assertThrows(IllegalArgumentException.class, () -> MenuItem.parse(bad), bad);
    }

    @Test
    void shippedMenuHasEightNonAlcoholicStalls() throws Exception {
        var yaml = new YamlConfiguration();
        yaml.load(Path.of("src/main/resources/food.yml").toFile());
        var ids = yaml.getStringList("menu").stream().map(MenuItem::parse).map(MenuItem::id).toList();
        assertEquals(MenuItem.IDS, ids);
        for (String id : ids) {
            Path pack = Path.of("../../../resourcepack/assets/nibiru");
            assertTrue(Files.isRegularFile(pack.resolve("items/food/" + id + ".json")), id);
            assertTrue(Files.isRegularFile(pack.resolve("textures/item/food/" + id + ".png")), id);
            assertTrue(Files.isRegularFile(Path.of("../../../models/grounds/food_" + id + ".bbmodel")), id);
        }
    }

    @Test
    void limitsHaveACooldownAndADailyCap(@TempDir Path dir) throws Exception {
        ZoneId zone = ZoneId.of("Europe/Bucharest");
        UUID player = UUID.randomUUID();
        Instant t = Instant.parse("2026-07-10T10:00:00Z");
        var limits = new Limit(dir.resolve("limits.yml").toFile(), zone);
        assertTrue(limits.available("food", player, t, 2, 30));
        limits.mark("food", player, t);
        assertFalse(limits.available("food", player, t.plusSeconds(29), 2, 30), "cooldown");
        assertTrue(limits.available("food", player, t.plusSeconds(30), 2, 30));
        limits.mark("food", player, t.plusSeconds(30));
        assertFalse(limits.available("food", player, t.plusSeconds(600), 2, 30), "daily cap");
        assertTrue(limits.available("football", player, t, 2, 30), "activities are separate");
        // Midnight in Bucharest (21:00 UTC in summer) resets the count.
        assertTrue(limits.available("food", player, Instant.parse("2026-07-10T21:00:01Z"), 2, 30));
        // Saved to disk.
        var reread = new Limit(dir.resolve("limits.yml").toFile(), zone);
        assertFalse(reread.available("food", player, t.plusSeconds(600), 2, 30));
    }
}
