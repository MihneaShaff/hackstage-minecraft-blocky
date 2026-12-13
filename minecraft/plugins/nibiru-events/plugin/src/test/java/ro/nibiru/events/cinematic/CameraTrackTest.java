package ro.nibiru.events.cinematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CameraTrackTest {

    private static CameraTrack.Key fixed(double t, double x, double y, double z, double yaw, double pitch) {
        return new CameraTrack.Key(t, x, y, z, yaw, pitch, null);
    }

    @Test
    void startsAndEndsOnTheKeys() {
        var track = new CameraTrack(List.of(fixed(0, 0, 80, 0, 10, 5), fixed(4, 20, 90, -10, 60, 20)), 4, Easing.EASE_IN_OUT);
        CameraTrack.Pose start = track.start();
        CameraTrack.Pose end = track.end();
        assertEquals(0, start.x(), 1e-9);
        assertEquals(80, start.y(), 1e-9);
        assertEquals(10, start.yaw(), 1e-4);
        assertEquals(20, end.x(), 1e-9);
        assertEquals(-10, end.z(), 1e-9);
        assertEquals(60, end.yaw(), 1e-4);
        assertEquals(20, end.pitch(), 1e-4);
        assertEquals(end, track.at(100), "clamped after the end");
    }

    @Test
    void easingSlowsTheStartButKeepsTheMiddle() {
        var linear = new CameraTrack(List.of(fixed(0, 0, 0, 0, 0, 0), fixed(10, 100, 0, 0, 0, 0)), 10, Easing.LINEAR);
        var eased = new CameraTrack(List.of(fixed(0, 0, 0, 0, 0, 0), fixed(10, 100, 0, 0, 0, 0)), 10, Easing.EASE_IN_OUT);
        assertEquals(10, linear.at(1).x(), 1e-9);
        assertTrue(eased.at(1).x() < 2, "eased start is slow");
        assertEquals(50, eased.at(5).x(), 1e-9);
    }

    @Test
    void yawTurnsTheShortWayThroughNorth() {
        var track = new CameraTrack(List.of(fixed(0, 0, 0, 0, 170, 0), fixed(2, 0, 0, 0, -170, 0)), 2, Easing.LINEAR);
        float mid = track.at(1).yaw();
        assertEquals(180, Math.abs(mid), 1e-3);
        for (double t = 0; t <= 2; t += 0.1) {
            assertTrue(Math.abs(track.at(t).yaw()) >= 170 - 1e-3, "never swings through 0: " + track.at(t).yaw());
        }
    }

    @Test
    void orbitKeepsTheTargetCentred() {
        // A full half circle around the origin, every key looking at it: every sample must face the centre.
        double[] target = {0, 0, 0};
        List<CameraTrack.Key> keys = new ArrayList<>();
        for (int i = 0; i <= 12; i++) {
            double a = Math.toRadians(i * 15);
            keys.add(new CameraTrack.Key(i, Math.sin(a) * 20, 10, Math.cos(a) * 20, 0, 0, target));
        }
        var track = new CameraTrack(keys, 12, Easing.EASE_IN_OUT);
        for (double t = 0; t <= 12; t += 0.35) {
            CameraTrack.Pose p = track.at(t);
            double expectedYaw = Spline.yaw(-p.x(), -p.z());
            assertEquals(0, Spline.delta(expectedYaw, p.yaw()), 1e-3, "yaw at " + t);
            assertEquals(Spline.pitch(-p.x(), -p.y(), -p.z()), p.pitch(), 1e-3, "pitch at " + t);
            double radius = Math.hypot(p.x(), p.z());
            assertEquals(20, radius, 0.1, "stays on the circle at " + t);
        }
    }

    @Test
    void pitchIsClamped() {
        var track = new CameraTrack(List.of(fixed(0, 0, 0, 0, 0, 89), fixed(1, 0, 0, 0, 0, 90)), 1, Easing.LINEAR);
        for (double t = 0; t <= 1; t += 0.1) {
            assertTrue(track.at(t).pitch() <= 90);
        }
    }
}
