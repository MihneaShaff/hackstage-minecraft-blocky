package ro.nibiru.core.service.path;

import org.junit.jupiter.api.Test;
import ro.nibiru.core.api.path.Route;
import ro.nibiru.core.api.path.RoutePoint;
import ro.nibiru.core.api.zone.Cuboid;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Routes on small drawn worlds. Ground blocks are at y 79, people stand at 80. */
class FinderTest {

    private static Shape box(double x0, double y0, double z0, double x1, double y1, double z1) {
        return new Shape(List.of(new double[]{x0, y0, z0, x1, y1, z1}), 0, 1);
    }

    static final Shape GRASS = new Shape(List.of(new double[]{0, 0, 0, 1, 1, 1}), 0, 1.8);
    static final Shape SLAB = box(0, 0, 0, 1, 0.5, 1), CARPET = box(0, 0, 0, 1, 1 / 16.0, 1);
    static final Shape FENCE_X = box(0, 0, 0.375, 1, 1.5, 0.625);
    static final Shape PANE_X = box(0, 0, 0.4375, 1, 1, 0.5625), PANE_Z = box(0.4375, 0, 0, 0.5625, 1, 1);
    static final Shape WATER = new Shape(List.of(), Shape.FORBIDDEN, 1), MAGMA = new Shape(List.of(new double[]{0, 0, 0, 1, 1, 1}), Shape.HURTS, 1);
    static final Shape DOOR = new Shape(List.of(), Shape.DOOR, 1);
    /** Climbs towards the east. */
    static final Shape STAIR_E = new Shape(List.of(new double[]{0, 0, 0, 1, 0.5, 1}, new double[]{0.5, 0.5, 0, 1, 1, 1}), 0, 1);

    /** A world made of boxes of one shape; later ones win. */
    private static final class World implements Grid.Chunks {
        private final Map<String, Shape> blocks = new HashMap<>();
        private final Map<Long, WalkChunk> built = new HashMap<>();

        World fill(Shape s, int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int x = x0; x <= x1; x++)
                for (int y = y0; y <= y1; y++)
                    for (int z = z0; z <= z1; z++) blocks.put(x + " " + y + " " + z, s);
            return this;
        }

        World ground(int x0, int z0, int x1, int z1) {
            return fill(Shape.FULL, x0, 79, z0, x1, 79, z1);
        }

        Shape at(double x, double y, double z) {
            return blocks.getOrDefault((int) Math.floor(x) + " " + (int) Math.floor(y) + " " + (int) Math.floor(z), Shape.AIR);
        }

        @Override
        public WalkChunk at(int cx, int cz) {
            return built.computeIfAbsent((long) cx << 32 | cz & 0xffffffffL,
                    k -> WalkChunk.build((x, y, z) -> blocks.get((cx * 16 + x) + " " + y + " " + (cz * 16 + z)), 64, 112));
        }

        Finder.Answer find(double x, double y, double z, double tx, double ty, double tz) {
            return find(x, y, z, tx, ty, tz, false, List.of());
        }

        Finder.Answer find(double x, double y, double z, double tx, double ty, double tz, boolean gentle, List<Cuboid> avoid) {
            Finder.Answer a = Finder.find(this, new double[]{x, y, z}, new double[]{tx, ty, tz}, 0.5, gentle, avoid, 2, System.nanoTime() + 5_000_000_000L);
            if (a.status() == Route.Status.FOUND) check(a);
            return a;
        }

        /** Nothing solid on the line itself, 5 cm above the floor, at the knees and at the head. */
        private void check(Finder.Answer a) {
            List<RoutePoint> points = a.points();
            Route r = new Route(Route.Status.FOUND, points, points.getLast().at(), java.time.Duration.ZERO);
            for (double at = 0; at <= r.length(); at += 0.05) {
                RoutePoint p = r.at(at);
                for (double up : new double[]{0.3, 0.9, 1.6}) {
                    double y = p.y() + up;
                    Shape s = at(p.x(), y, p.z());
                    assertFalse(solid(s, p.x() - Math.floor(p.x()), y - Math.floor(y), p.z() - Math.floor(p.z())),
                            "through a block at " + p.x() + " " + y + " " + p.z());
                }
            }
        }
    }

    /** Only what the tests draw: full blocks, and strips through the middle. */
    private static boolean solid(Shape s, double x, double y, double z) {
        if (s == Shape.FULL || s == GRASS || s == MAGMA) return true;
        if (s == SLAB) return y < 0.5;
        if (s == STAIR_E) return y < 0.5 || x > 0.5;
        if (s == FENCE_X || s == PANE_X) return Math.abs(z - 0.5) < 0.06;
        return s == PANE_Z && Math.abs(x - 0.5) < 0.06;
    }

    private static double length(Finder.Answer a) {
        return a.points().getLast().at();
    }

    @Test
    void straightAcrossOpenGround() {
        Finder.Answer a = new World().ground(0, 0, 40, 40).find(2.5, 80, 2.5, 37.5, 80, 21.5);
        assertEquals(Route.Status.FOUND, a.status());
        assertEquals(Math.hypot(35, 19), length(a), 0.05);
        assertEquals(2, a.points().size(), "one straight line");
    }

    @Test
    void aroundAWall() {
        World w = new World().ground(0, 0, 40, 40).fill(Shape.FULL, 20, 80, 0, 20, 82, 30);
        Finder.Answer a = w.find(5.5, 80, 5.5, 35.5, 80, 5.5);
        assertEquals(Route.Status.FOUND, a.status());
        assertTrue(length(a) > 55, "goes round the end of the wall: " + length(a));
        assertTrue(a.points().stream().anyMatch(p -> p.z() > 31));
    }

    @Test
    void neverBetweenTwoBlocksThatTouchAtTheCorner() {
        World w = new World().ground(0, 0, 10, 10);
        for (int i = 0; i <= 10; i++) w.fill(Shape.FULL, i, 80, 10 - i, i, 81, 10 - i);
        assertEquals(Route.Status.NO_ROUTE, w.find(1.5, 80, 1.5, 9.5, 80, 9.5).status());
    }

    @Test
    void fencesPanesAndLowRoofsStopPeople() {
        assertEquals(Route.Status.NO_ROUTE, new World().ground(0, 0, 10, 20).fill(FENCE_X, 0, 80, 10, 10, 80, 10)
                .find(5.5, 80, 2.5, 5.5, 80, 18.5).status());
        assertEquals(Route.Status.NO_ROUTE, new World().ground(0, 0, 10, 20).fill(PANE_X, 0, 80, 10, 10, 81, 10)
                .find(5.5, 80, 2.5, 5.5, 80, 18.5).status());
        assertEquals(Route.Status.NO_ROUTE, new World().ground(0, 0, 10, 20).fill(Shape.FULL, 0, 81, 10, 10, 82, 10)
                .find(5.5, 80, 2.5, 5.5, 80, 18.5).status());
    }

    @Test
    void noStepOverAFenceFromASlab() {
        World w = new World().ground(0, 0, 10, 20).fill(FENCE_X, 0, 80, 10, 10, 80, 10).fill(SLAB, 5, 80, 9, 5, 80, 9);
        assertEquals(Route.Status.FOUND, w.find(5.5, 80, 2.5, 5.5, 80, 18.5).status(), "0.5 up, then 1.0: a jump");
        World high = new World().ground(0, 0, 10, 20).fill(FENCE_X, 0, 80, 10, 10, 80, 10).fill(CARPET, 5, 80, 9, 5, 80, 9);
        assertEquals(Route.Status.NO_ROUTE, high.find(5.5, 80, 2.5, 5.5, 80, 18.5).status(), "1.44 is too high");
    }

    @Test
    void throughADoorButNotThroughTheWallNextToIt() {
        World w = new World().ground(0, 0, 20, 20).fill(Shape.FULL, 0, 80, 10, 20, 83, 10).fill(DOOR, 14, 80, 10, 14, 81, 10);
        Finder.Answer a = w.find(5.5, 80, 5.5, 5.5, 80, 15.5);
        assertEquals(Route.Status.FOUND, a.status());
        assertTrue(a.points().stream().anyMatch(p -> Math.abs(p.x() - 14.5) < 0.01 && Math.abs(p.z() - 10.5) < 1.01));
    }

    @Test
    void upTheStairsInOneSlope() {
        World w = new World().ground(0, 0, 40, 6).fill(Shape.FULL, 15, 80, 0, 40, 84, 6);
        for (int i = 0; i < 5; i++) w.fill(Shape.FULL, 10 + i, 80, 0, 10 + i, 80 + i, 6).fill(STAIR_E, 10 + i, 80 + i, 0, 10 + i, 80 + i, 6);
        Finder.Answer a = w.find(2.5, 80, 3.5, 30.5, 85, 3.5);
        assertEquals(Route.Status.FOUND, a.status());
        assertEquals(85, a.points().getLast().y(), 0.01);
        assertTrue(a.points().size() <= 5, "flat, slope, flat: " + a.points());
        assertEquals(Route.Status.FOUND, w.find(30.5, 85, 3.5, 2.5, 80, 3.5).status());
    }

    @Test
    void stepsOfOneBlockButNotTwo() {
        World w = new World().ground(0, 0, 20, 5).fill(Shape.FULL, 10, 80, 0, 20, 80, 5);
        assertEquals(Route.Status.FOUND, w.find(2.5, 80, 2.5, 17.5, 81, 2.5).status());
        World two = new World().ground(0, 0, 20, 5).fill(Shape.FULL, 10, 80, 0, 20, 81, 5);
        assertEquals(Route.Status.NO_ROUTE, two.find(2.5, 80, 2.5, 17.5, 82, 2.5).status());
        assertEquals(Route.Status.FOUND, two.find(17.5, 82, 2.5, 2.5, 80, 2.5).status(), "down is fine");
    }

    @Test
    void gentleRoutesUseTheStairs() {
        World w = new World().ground(0, 0, 30, 20).fill(Shape.FULL, 10, 80, 0, 30, 80, 20).fill(STAIR_E, 10, 80, 18, 10, 80, 18);
        assertTrue(w.find(5.5, 80, 2.5, 17.5, 81, 2.5).points().stream().allMatch(p -> p.z() < 10), "a jump is shorter");
        for (boolean back : new boolean[]{false, true}) {
            Finder.Answer a = back ? w.find(17.5, 81, 2.5, 5.5, 80, 2.5, true, List.of()) : w.find(5.5, 80, 2.5, 17.5, 81, 2.5, true, List.of());
            assertEquals(Route.Status.FOUND, a.status());
            assertTrue(a.points().stream().anyMatch(p -> Math.abs(p.z() - 18.5) < 0.6), "by the stair: " + a.points());
        }
        assertEquals(Route.Status.NO_ROUTE, new World().ground(0, 0, 20, 5).fill(Shape.FULL, 10, 80, 0, 20, 80, 5)
                .find(2.5, 80, 2.5, 17.5, 81, 2.5, true, List.of()).status());
    }

    @Test
    void walksAroundABench() {
        World w = new World().ground(0, 0, 20, 12).fill(SLAB, 10, 80, 5, 10, 80, 7);
        Finder.Answer a = w.find(2.5, 80, 6.5, 17.5, 80, 6.5);
        assertEquals(Route.Status.FOUND, a.status());
        assertTrue(a.points().stream().allMatch(p -> p.y() == 80), "over the seat: " + a.points());
        World kerb = new World().ground(0, 0, 20, 12).fill(SLAB, 10, 80, 0, 10, 80, 12);
        assertEquals(Route.Status.FOUND, kerb.find(2.5, 80, 6.5, 17.5, 80, 6.5).status(), "no way around");
    }

    @Test
    void noJumpUnderALowCeiling() {
        World w = new World().ground(0, 0, 20, 5).fill(Shape.FULL, 10, 80, 0, 20, 80, 5).fill(Shape.FULL, 0, 82, 0, 9, 82, 5);
        assertEquals(Route.Status.NO_ROUTE, w.find(2.5, 80, 2.5, 17.5, 81, 2.5).status());
    }

    @Test
    void dropsThreeBlocksButNotFour() {
        World three = new World().ground(0, 0, 10, 5).fill(Shape.FULL, 11, 76, 0, 20, 76, 5);
        assertEquals(Route.Status.FOUND, three.find(2.5, 80, 2.5, 17.5, 77, 2.5).status());
        World four = new World().ground(0, 0, 10, 5).fill(Shape.FULL, 11, 75, 0, 20, 75, 5);
        assertEquals(Route.Status.NO_ROUTE, four.find(2.5, 80, 2.5, 17.5, 76, 2.5).status());
    }

    @Test
    void waterAndHotFloorsAreNotWalkedOn() {
        World w = new World().ground(0, 0, 20, 10).fill(WATER, 8, 79, 0, 10, 79, 10).fill(Shape.FULL, 8, 78, 0, 10, 78, 10);
        assertEquals(Route.Status.NO_ROUTE, w.find(2.5, 80, 5.5, 17.5, 80, 5.5).status());
        World hot = new World().ground(0, 0, 20, 10).fill(MAGMA, 8, 79, 0, 10, 79, 10);
        assertEquals(Route.Status.NO_ROUTE, hot.find(2.5, 80, 5.5, 17.5, 80, 5.5).status());
    }

    @Test
    void pavingIsPreferredOverGrass() {
        World w = new World().fill(GRASS, 0, 79, 0, 40, 79, 40).ground(0, 18, 40, 22);
        Finder.Answer a = w.find(2.5, 80, 14.5, 37.5, 80, 14.5);
        assertTrue(a.points().stream().anyMatch(p -> p.z() > 18), "uses the path: " + a.points());
        assertTrue(length(a) < 44, "without a silly detour: " + length(a));
    }

    @Test
    void keepsAwayFromWallsWhereThereIsRoom() {
        World w = new World().ground(0, 0, 40, 10).fill(Shape.FULL, 0, 80, 0, 40, 82, 0);
        for (RoutePoint p : w.find(2.5, 80, 5.5, 37.5, 80, 5.5).points()) assertTrue(p.z() > 2);
        // Around the corner of a building there is at least half a block.
        World corner = new World().ground(0, 0, 40, 40).fill(Shape.FULL, 10, 80, 10, 30, 84, 30);
        for (RoutePoint p : corner.find(5.5, 80, 20.5, 20.5, 80, 5.5).points()) {
            assertTrue(p.x() < 9.5 || p.z() < 9.5, "corner too tight: " + p);
        }
    }

    @Test
    void closedAreasAreLeftOut() {
        World w = new World().ground(0, 0, 40, 40);
        List<Cuboid> closed = List.of(Cuboid.of(15, 60, 0, 25, 100, 30));
        Finder.Answer a = w.find(5.5, 80, 5.5, 35.5, 80, 5.5, false, closed);
        assertEquals(Route.Status.FOUND, a.status());
        assertTrue(a.points().stream().anyMatch(p -> p.z() > 31));
        assertEquals(Route.Status.GOAL_BLOCKED, w.find(5.5, 80, 5.5, 20.5, 80, 5.5, false, closed).status());
    }

    @Test
    void aClosedRoomIsFoundOutQuickly() {
        World w = new World().ground(-150, -150, 150, 150).fill(Shape.FULL, 100, 80, 100, 106, 83, 106).fill(Shape.AIR, 101, 80, 101, 105, 83, 105);
        Finder.Answer a = w.find(-140.5, 80, -140.5, 103.5, 80, 103.5);
        assertEquals(Route.Status.NO_ROUTE, a.status());
        assertTrue(a.expanded() < 200, "searched " + a.expanded());
    }

    @Test
    void inTheAirAndInTheVoid() {
        World w = new World().ground(0, 0, 20, 20);
        assertEquals(Route.Status.FOUND, w.find(5.5, 81.2, 5.5, 15.5, 80, 15.5).status(), "in the middle of a jump");
        assertEquals(Route.Status.FOUND, w.find(5.5, 80, 5.5, 15.5, 81.1, 15.5).status());
        assertEquals(Route.Status.START_BLOCKED, w.find(40.5, 80, 5.5, 15.5, 80, 15.5).status());
        assertEquals(Route.Status.GOAL_BLOCKED, w.find(5.5, 80, 5.5, 30.5, 80, 15.5).status());
    }

    @Test
    void panesAlongTheWayDontBlockIt() {
        World w = new World().ground(0, 0, 4, 20).fill(Shape.FULL, 0, 80, 10, 4, 82, 10).fill(Shape.AIR, 2, 80, 10, 2, 81, 10)
                .fill(PANE_Z, 1, 80, 8, 1, 81, 9);
        assertEquals(Route.Status.FOUND, w.find(2.5, 80, 2.5, 2.5, 80, 18.5).status());
    }

    @Test
    void measuresAlongTheRoute() {
        Finder.Answer a = new World().ground(0, 0, 40, 40).fill(Shape.FULL, 20, 80, 0, 20, 82, 30).find(5.5, 80, 5.5, 35.5, 80, 5.5);
        Route r = new Route(Route.Status.FOUND, a.points(), length(a), java.time.Duration.ZERO);
        for (double at = 0; at < r.length(); at += 3) {
            RoutePoint p = r.at(at);
            Route.Spot s = r.nearest(p.x(), p.y(), p.z());
            assertEquals(at, s.at(), 0.01);
            assertEquals(0, s.offset(), 0.01);
        }
        assertEquals(5, r.nearest(5.5, 85, 5.5).offset(), 0.3);
    }
}
