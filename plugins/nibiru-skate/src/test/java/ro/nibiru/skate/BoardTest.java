package ro.nibiru.skate;

import org.junit.jupiter.api.Test;
import ro.nibiru.skate.Board.Happening;
import ro.nibiru.skate.Board.Mode;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

/** Rides on the real park, so a new geometry that can't be ridden fails the build. */
class BoardTest {

    static final Park PARK = Park.load();
    static final Controls W = keys(true, false, false, false, false), S = keys(false, true, false, false, false),
            SPACE = keys(false, false, false, false, true);

    static Controls keys(boolean w, boolean s, boolean a, boolean d, boolean space) {
        return new Controls(w, s, a, d, space, false, Double.NaN);
    }

    static Board at(double x, double z, double yaw) {
        return new Board(PARK, new Random(1), x, z, yaw);
    }

    /** Runs with the server at {@code tps}; every position is checked for clipping. */
    static List<Board.Event> ride(Board b, double seconds, double tps, BiFunction<Double, Board, Controls> keys) {
        List<Board.Event> all = new ArrayList<>();
        for (double t = 0; t < seconds; t += 1 / tps) {
            var now = b.advance(1 / tps, keys.apply(t, b));
            all.addAll(now);
            trace(b, t, now);
            assertTrue(PARK.free(b.x, b.z, b.y), "in a wall at " + b.x + " " + b.z);
            assertTrue(b.y >= PARK.height(b.x, b.z) - 1e-6 || b.mode == Mode.GRIND, "under the surface at " + b.x + " " + b.y + " " + b.z);
            assertTrue(b.drawY() >= PARK.height(b.x, b.z) - 1e-6 || b.mode == Mode.GRIND);
        }
        return all;
    }

    /** Set -Dtrace to read a ride. */
    static void trace(Board b, double t, List<Board.Event> e) {
        if (TRACE) System.out.printf("%.2f %s x%.2f y%.2f z%.2f v%.1f h%.0f pitch%.0f %s%n", t, b.mode, b.x, b.y, b.z,
                b.mode == Mode.AIR ? b.vy : b.speed, Math.toDegrees(b.heading), Math.toDegrees(b.pitch), e);
    }

    static final boolean TRACE = System.getenv("TRACE") != null;

    static boolean has(List<Board.Event> e, Happening h) {
        return e.stream().anyMatch(x -> x.what() == h);
    }

    @Test
    void pushesAndBrakesOnTheFlat() {
        Board b = at(120, 209.5, -90);
        ride(b, 2.5, 20, (t, r) -> W);
        assertTrue(b.speed > 5, "speed " + b.speed);
        assertTrue(b.x > 127);
        ride(b, 1.5, 20, (t, r) -> S);
        assertEquals(0, b.speed, .01);
    }

    @Test
    void oneClickIsOneKick() {
        Board b = at(120, 209.5, -90);
        b.kick();
        var e = ride(b, .05, 20, (t, r) -> Controls.NONE);
        assertEquals(Board.KICK, b.speed, .15, "after one click");
        assertTrue(e.isEmpty(), "a kick is no trick: " + e);
        ride(b, 1, 20, (t, r) -> Controls.NONE);
        assertTrue(b.speed > 1.5, "rolls on: " + b.speed);
    }

    /** Twenty clicks a second change nothing but the push rhythm: never faster than W, never a trick, never a fall. */
    @Test
    void spamClickingCannotBreakPhysics() {
        Board b = at(120, 209.5, -90), w = at(120, 209.5, -90);
        double top = 0;
        List<Board.Event> all = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            b.kick();
            all.addAll(ride(b, .05, 20, (t, r) -> Controls.NONE));
            top = Math.max(top, b.speed);
        }
        ride(w, 2.5, 20, (t, r) -> W);
        assertTrue(top <= Board.PUSH_SPEED + 1e-9, "top " + top);
        assertTrue(b.speed > 5, "clicking does push: " + b.speed + " (W gives " + w.speed + ")");
        assertTrue(all.stream().noneMatch(x -> x.what() != Happening.BUMP), "" + all);
    }

    @Test
    void clicksDoNothingInTheAirOrOnARamp() {
        Board b = at(120, 209.5, -90);
        ride(b, .1, 20, (t, r) -> SPACE);
        ride(b, .1, 20, (t, r) -> Controls.NONE); // popped
        assertEquals(Mode.AIR, b.mode);
        double before = Math.hypot(b.vx, b.vz);
        b.kick();
        ride(b, .1, 20, (t, r) -> Controls.NONE);
        assertEquals(before, Math.hypot(b.vx, b.vz), .2);
    }

    @Test
    void sameRideAtAnyTickRate() {
        double[][] end = new double[3][];
        double[] tps = {20, 10, 37};
        for (int i = 0; i < 3; i++) {
            Board b = at(128, 141, 0);
            b.speed = 6;
            ride(b, 3, tps[i], (t, r) -> Controls.NONE);
            end[i] = new double[]{b.x, b.y, b.z};
        }
        assertArrayEquals(end[0], end[1], .35);
        assertArrayEquals(end[0], end[2], .35);
    }

    @Test
    void dropIntoThePoolRollsUpTheOtherSideAndComesBack() {
        Board b = at(112.9, 141, -90);
        double[] far = {0, 0};
        ride(b, 12, 20, (t, r) -> {
            far[0] = Math.max(far[0], r.speed);
            far[1] = Math.max(far[1], r.x);
            return t < 1.2 ? W : Controls.NONE;
        });
        assertTrue(far[0] > 8 && far[0] < Board.TOP_SPEED, "top speed " + far[0]);
        assertTrue(far[1] > 138, "reached " + far[1]);
        assertTrue(b.x > 113 && b.x < 143, "still in the pool at " + b.x);
    }

    @Test
    void airOutOfTheHalfPipeLandsBackInTheRamp() {
        Board b = at(165, 165, -90);
        b.speed = 13.5;
        double[] top = {0};
        boolean[] spun = {false};
        var e = ride(b, 2.4, 20, (t, r) -> {
            top[0] = Math.max(top[0], r.y);
            if (r.mode == Mode.AIR && Math.abs(r.spun) < Math.toRadians(150) && !spun[0]) return keys(false, false, false, true, false);
            spun[0] |= r.mode == Mode.AIR;
            return Controls.NONE;
        });
        assertTrue(top[0] > 85, "height " + top[0]);
        assertTrue(has(e, Happening.LAND), "no landing: " + e);
        assertFalse(has(e, Happening.BAIL), "bail: " + e);
        assertTrue(b.x < 176, "came back down, x " + b.x);
    }

    @Test
    void pumpingTheHalfPipeGainsHeight() {
        Board b = at(163, 165, -90);
        double[] top = {0, 0};
        ride(b, 25, 20, (t, r) -> {
            top[t < 4 ? 0 : 1] = Math.max(top[t < 4 ? 0 : 1], r.y);
            return r.y > 82.5 || r.mode != Mode.GROUND ? Controls.NONE : W;
        });
        System.out.println("half pipe: " + top[0] + " then " + top[1]);
        assertTrue(top[1] > 85, "height " + top[1]);
    }

    @Test
    void holdingForwardCarriesOntoTheDeck() {
        Board b = at(165, 165, -90);
        b.speed = 12;
        var e = ride(b, 1.6, 20, (t, r) -> r.x > 176.5 && r.mode == Mode.GROUND ? S : W);
        assertTrue(b.x > 176 && b.y > 83.9, "on the deck: " + b.x + " " + b.y + " " + e);
    }

    @Test
    void megaRampClearsTheGap() {
        double[] s = PARK.point("skate.trick.1");
        Board b = at(s[0], s[2], s[3]);
        var e = ride(b, 9, 20, (t, r) -> r.z > 190 ? W : Controls.NONE);
        assertTrue(has(e, Happening.LAND), "" + e);
        assertFalse(has(e, Happening.BAIL), "bail: " + e);
        assertTrue(b.z < 176, "past the landing: " + b.z);
    }

    @Test
    void ollieGetsOntoTheManualPad() {
        Board b = at(158, 190, -90);
        b.speed = 5;
        var e = ride(b, .9, 20, (t, r) -> t < .12 ? SPACE : Controls.NONE);
        assertTrue(has(e, Happening.POP));
        assertEquals(80.5, b.y, .1);
    }

    @Test
    void curbStopsWithoutAnOllie() {
        Board b = at(158, 190, -90);
        b.speed = 5;
        ride(b, .8, 20, (t, r) -> Controls.NONE);
        assertTrue(b.x < 160.1, "x " + b.x);
        assertEquals(80, b.y, .1);
    }

    @Test
    void grindsTheFlatRail() {
        var rail = PARK.rails.stream().filter(r -> r.name().equals("flat_161")).findFirst().orElseThrow().points();
        Board b = at(rail[0][0], rail[0][2] - 2.6, 0);
        b.speed = 6;
        var e = ride(b, 2.5, 20, (t, r) -> r.mode == Mode.GRIND ? keys(false, false, r.balance > 0, r.balance < 0, false)
                : t < .3 ? SPACE : Controls.NONE);
        assertTrue(e.stream().anyMatch(x -> x.trick() == Trick.FIFTY), "" + e);
        assertFalse(has(e, Happening.BAIL), "" + e);
        assertTrue(b.z > rail[1][2]);
    }

    /** As in the game: W held, SPACE held for half a second, let go somewhere before the rail. */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(doubles = {.5, 1, 2, 3})
    void fullOllieOntoTheFlatRail(double before) {
        var rail = PARK.rails.stream().filter(r -> r.name().equals("flat_161")).findFirst().orElseThrow().points();
        Board b = at(rail[0][0], rail[0][2] - 12, 0);
        double pop = rail[0][2] - before;
        boolean[] released = {false};
        var e = ride(b, 4, 20, (t, r) -> {
            if (r.mode == Mode.GRIND) return keys(false, false, r.balance > 0, r.balance < 0, false);
            if (released[0] || r.z >= pop) { released[0] = true; return Controls.NONE; }
            return keys(true, false, false, false, r.z > pop - 3.5);
        });
        assertTrue(has(e, Happening.GRIND), before + " m before: " + e);
    }

    @Test
    void unfinishedFlipIsABail() {
        Board b = at(120, 209.5, -90);
        b.speed = 5;
        var e = ride(b, .75, 20, (t, r) -> t < .05 || r.mode == Mode.AIR && r.vy < -1 ? SPACE : Controls.NONE);
        assertTrue(has(e, Happening.FLIP) && has(e, Happening.BAIL), "" + e);
        e = ride(b, 2, 20, (t, r) -> Controls.NONE);
        assertTrue(has(e, Happening.RESPAWN));
        assertEquals(Mode.GROUND, b.mode);
    }

    @Test
    void kickflipInTime() {
        Board b = at(120, 209.5, -90);
        b.speed = 5;
        var e = ride(b, 1.6, 20, (t, r) -> t < .4 || r.mode == Mode.AIR && r.airTime > .06 && r.airTime < .2 ? SPACE : Controls.NONE);
        assertTrue(e.stream().anyMatch(x -> x.trick() == Trick.KICKFLIP), "" + e);
        assertTrue(has(e, Happening.LAND), "" + e);
        assertFalse(has(e, Happening.BAIL), "" + e);
    }

    @Test
    void mouseSteersOnlyAwayFromTheHeading() {
        Board b = at(120, 209.5, 0);
        b.advance(.1, new Controls(false, false, false, false, false, false, 40));
        assertEquals(0, Math.toDegrees(b.heading), .01, "a view that starts off line does not turn the board");
        b.advance(.5, new Controls(false, false, false, false, false, false, 10));
        assertEquals(0, Math.toDegrees(b.heading), .01, "looking back to the front either");
        b.advance(1.5, new Controls(false, false, false, false, false, false, 60));
        assertEquals(50, Math.toDegrees(b.heading), 4);
    }

    @Test
    void randomKeysNeverLeaveThePark() {
        for (int seed = 0; seed < 60; seed++) {
            Random r = new Random(seed);
            double[] p = PARK.point("skate.spawn." + (1 + seed % 5));
            Board b = new Board(PARK, r, p[0], p[2], p[3]);
            Controls[] now = {W};
            ride(b, 60, 20, (t, x) -> {
                if (r.nextInt(8) == 0) now[0] = new Controls(r.nextInt(3) > 0, r.nextInt(6) == 0, r.nextInt(3) == 0, r.nextInt(3) == 0,
                        r.nextInt(3) == 0, r.nextInt(9) == 0, r.nextInt(360) - 180);
                return now[0];
            });
        }
    }
}
