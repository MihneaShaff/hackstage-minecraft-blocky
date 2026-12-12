package ro.nibiru.events.cinematic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SplineTest {

    @Test
    void passesThroughEveryKeyAndClampsAtTheEnds() {
        double[] t = {0, 1, 3, 4};
        double[] v = {0, 10, -5, 2};
        for (int i = 0; i < t.length; i++) {
            assertEquals(v[i], Spline.at(t, v, t[i]), 1e-9);
        }
        assertEquals(0, Spline.at(t, v, -3), 1e-9);
        assertEquals(2, Spline.at(t, v, 99), 1e-9);
    }

    @Test
    void evenlySpacedKeysMatchClassicCatmullRom() {
        double[] t = {0, 1, 2, 3};
        double[] v = {0, 4, 1, 7};
        for (double s = 0; s <= 1; s += 0.125) {
            assertEquals(Spline.uniform(v[0], v[1], v[2], v[3], s), Spline.at(t, v, 1 + s), 1e-9);
        }
    }

    @Test
    void evenlySpacedCollinearKeysMoveAtConstantSpeed() {
        double[] t = {0, 2, 4, 6};
        double[] v = {0, 10, 20, 30};
        for (double time = 0; time <= 6; time += 0.25) {
            assertEquals(time * 5, Spline.at(t, v, time), 1e-9);
        }
    }

    @Test
    void singleKeyHoldsAndNoKeysFail() {
        assertEquals(7, Spline.at(new double[]{2}, new double[]{7}, 10), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> Spline.at(new double[0], new double[0], 0));
    }

    @Test
    void easingHitsBothEndsAndIsSymmetric() {
        for (Easing e : Easing.values()) {
            assertEquals(0, e.apply(0), 1e-12);
            assertEquals(1, e.apply(1), 1e-12);
            assertEquals(1, e.apply(5), 1e-12);
            double last = -1;
            for (double x = 0; x <= 1; x += 0.05) {
                double y = e.apply(x);
                assertTrue(y >= last, e + " must not go backwards");
                last = y;
            }
        }
        assertEquals(0.5, Easing.EASE_IN_OUT.apply(0.5), 1e-12);
        assertEquals(1 - Easing.EASE_IN_OUT.apply(0.2), Easing.EASE_IN_OUT.apply(0.8), 1e-12);
        assertTrue(Easing.EASE_IN_OUT.apply(0.05) < 0.01, "slow start");
        assertEquals(0.3, Easing.LINEAR.apply(0.3), 1e-12);
    }

    @Test
    void easingNamesParse() {
        assertEquals(Easing.LINEAR, Easing.parse("linear"));
        assertEquals(Easing.EASE_IN_OUT, Easing.parse("ease-in-out"));
        assertEquals(Easing.EASE_IN_OUT, Easing.parse("EASE_IN_OUT"));
        assertEquals(Easing.EASE_OUT, Easing.parse("ease-out"));
        assertThrows(IllegalArgumentException.class, () -> Easing.parse("bounce"));
    }

    @Test
    void yawUnwrapsTheShortWayRound() {
        assertArrayEquals(new double[]{170, 190}, Spline.unwrap(new double[]{170, -170}), 1e-9);
        assertArrayEquals(new double[]{-170, -190}, Spline.unwrap(new double[]{-170, 170}), 1e-9);
        assertArrayEquals(new double[]{0, 90, 180, 270, 360}, Spline.unwrap(new double[]{0, 90, 180, -90, 0}), 1e-9);
        assertArrayEquals(new double[]{10, 20}, Spline.unwrap(new double[]{10, 20}), 1e-9);
    }

    @Test
    void anglesWrapIntoMinecraftRange() {
        assertEquals(-170, Spline.wrap(190), 1e-9);
        assertEquals(-180, Spline.wrap(180), 1e-9);
        assertEquals(0, Spline.wrap(720), 1e-9);
        assertEquals(20, Spline.delta(170, -170), 1e-9);
        assertEquals(-20, Spline.delta(-170, 170), 1e-9);
        assertEquals(180, Spline.delta(0, 180), 1e-9);
    }

    @Test
    void yawAndPitchFollowMinecraftConventions() {
        assertEquals(0, Spline.yaw(0, 1), 1e-9);     // +Z = south = yaw 0
        assertEquals(90, Spline.yaw(-1, 0), 1e-9);   // -X = west = yaw 90
        assertEquals(180, Math.abs(Spline.yaw(0, -1)), 1e-9);
        assertEquals(45, Spline.pitch(1, -1, 0), 1e-9); // looking down is positive
        assertEquals(-90, Spline.pitch(0, 1, 0), 1e-9);
    }
}
