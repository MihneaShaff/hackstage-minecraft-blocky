package ro.nibiru.events.rides;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class RidesTest {

    // ------------------------------------------------------------------ Ferris wheel

    @Test
    void wheelTurnsOneGondolaPerStepAndAFullTurnTakesNinetySeconds() {
        var wheel = new RideMath.Wheel(20, 2, 2.5);
        assertEquals(90, wheel.turn(), 1e-9);
        assertEquals(0, wheel.steps(0), 1e-9);
        assertEquals(0, wheel.steps(1.9), 1e-9);          // dwelling: boarding window
        assertTrue(wheel.dwelling(1.9));
        assertFalse(wheel.dwelling(2.1));
        assertEquals(.5, wheel.steps(2 + 1.25), 1e-9);    // half way through the eased move
        assertEquals(1, wheel.steps(4.5), 1e-9);
        assertEquals(20, wheel.steps(90), 1e-9);
        assertEquals(2.3, wheel.untilDwell(2.2), 1e-9);
        assertEquals(0, wheel.untilDwell(4.6), 1e-9);
    }

    @Test
    void theBoardingGondolaIsAtTheBottomAndComesBackAfterATurn() {
        var wheel = new RideMath.Wheel(20, 2, 2.5);
        for (long step = 0; step < 45; step++) {
            int g = wheel.bottom(step);
            assertEquals(-1, Math.sin(wheel.angle(g, step)), 1e-9, "gondola " + g + " at step " + step);
            assertEquals(-1, Math.sin(wheel.angle(g, step + 20)), 1e-9);
            assertTrue(Math.sin(wheel.angle(g, step + 10)) > .999, "half a turn later it is at the top");
        }
    }

    @Test
    void wheelMovesSmoothly() {
        var wheel = new RideMath.Wheel(20, 2, 2.5);
        double previous = 0;
        for (double t = 0; t < 95; t += .05) {
            double steps = wheel.steps(t);
            assertTrue(steps >= previous - 1e-12);
            assertTrue(steps - previous < .05, "no jump at " + t);
            previous = steps;
        }
    }

    // ------------------------------------------------------------------ spinning rides

    @Test
    void spinAngleIsTheIntegralOfTheSpeed() {
        double run = 45, ramp = 5, omega = .5;
        double integral = 0, dt = .0005;
        for (double t = 0; t < run; t += dt) {
            integral += RideMath.spinSpeed(t + dt / 2, run, ramp, omega) * dt;
            if (Math.abs(t - 3) < dt / 2 || Math.abs(t - 20) < dt / 2 || Math.abs(t - 43) < dt / 2)
                assertEquals(integral, RideMath.spinAngle(t + dt, run, ramp, omega), 1e-3, "t=" + t);
        }
        assertEquals(omega * (run - ramp), RideMath.spinAngle(run, run, ramp, omega), 1e-9);
        assertEquals(0, RideMath.spinSpeed(0, run, ramp, omega));
        assertEquals(omega, RideMath.spinSpeed(20, run, ramp, omega));
        assertEquals(0, RideMath.spinSpeed(run, run, ramp, omega));
    }

    @Test
    void swingChairsFlyOutAsSpeedBuilds() {
        double rest = Math.asin(2 / Math.hypot(2, 7));
        assertEquals(rest, RideMath.swingTilt(0, 4, Math.hypot(2, 7), rest), 1e-12);
        double fast = RideMath.swingTilt(1.0, 4, Math.hypot(2, 7), rest);
        assertTrue(Math.toDegrees(fast) > 40 && Math.toDegrees(fast) < 55, "tilt " + Math.toDegrees(fast));
        double radius = 4 + Math.hypot(2, 7) * Math.sin(fast);
        // Equilibrium: tan(phi) = omega^2 R / g.
        assertEquals(Math.tan(fast), radius / RideMath.G, 1e-6);
        assertTrue(RideMath.swingTilt(.6, 4, 7.28, rest) < fast);
    }

    @Test
    void carouselHorsesBobOutOfStep() {
        for (double t = 0; t < 10; t += .1) {
            double a = RideMath.bob(t, 0, .45, 2.6);
            assertTrue(a >= 0 && a <= .45);
        }
        assertNotEquals(RideMath.bob(1, 0, .45, 2.6), RideMath.bob(1, 1, .45, 2.6), 1e-3);
    }

    // ------------------------------------------------------------------ drop tower

    @Test
    void dropTowerLiftsPausesFallsAndStopsAtTheBase() {
        var drop = new RideMath.Drop(36, 16, 5, 10);
        assertEquals(0, drop.at(0), 1e-9);
        assertEquals(18, drop.at(8), 1e-9);
        assertEquals(36, drop.at(16), 1e-9);
        assertEquals(36, drop.at(20.9), 1e-9);
        assertEquals(3, drop.countdown(18.5));
        assertEquals(1, drop.countdown(20.5));
        assertEquals(0, drop.countdown(22));
        // Free fall: the brake engages at 10 blocks, after sqrt(2*26/g) seconds.
        double brakeAt = drop.dropAt() + drop.fallTime();
        assertEquals(10, drop.at(brakeAt), 1e-6);
        assertEquals(Math.sqrt(2 * 26 / RideMath.G), drop.fallTime(), 1e-9);
        assertEquals(0, drop.at(drop.duration()), 1e-9);
        assertEquals(0, drop.at(drop.duration() + 5), 1e-9);
        // Monotonic fall, never below the base, never a jump of more than a block per tick.
        double previous = drop.at(drop.dropAt());
        for (double t = drop.dropAt(); t <= drop.duration() + .5; t += .05) {
            double h = drop.at(t);
            assertTrue(h <= previous + 1e-9 && h >= 0);
            assertTrue(previous - h < 1.3, "speed at " + t);
            previous = h;
        }
        // Soft brake: under 3 g.
        assertTrue(drop.brakeSpeed() / drop.brakeTime() < 3 * RideMath.G);
    }

    // ------------------------------------------------------------------ roller coaster

    private static CoasterTrack track() {
        return new CoasterTrack(26, 11, 2, 3.5, 15, 3, .02, 4);
    }

    @Test
    void coasterTrackFollowsTheGeneratorEllipse() {
        var track = track();
        // The ellipse is a bit over 120 blocks around, plus the climbs.
        assertTrue(track.length() > 120 && track.length() < 160, "length " + track.length());
        var start = track.point(0);
        assertEquals(26, start.x(), 1e-6);
        assertEquals(0, start.z(), 1e-6);
        // Every sampled point is within half a block (plan) of ey's track blocks and on the smoothed heights.
        for (double d = 0; d < track.length(); d += .5) {
            var p = track.point(d);
            double t = Math.atan2(p.z() / 11, p.x() / 26);
            if (t < 0) t += 2 * Math.PI;
            double blockY = 2 + Math.round(Math.max(0, CoasterTrack.hill(t)));
            assertEquals(blockY, p.y(), 2.1, "height at " + d);
        }
        // The lift hill tops out at about 18 blocks above the base, at t = 1.2.
        var top = track.point(track.liftEnd());
        assertTrue(top.y() > 15, "lift top " + top.y());
        assertTrue(track.onLift(1) && !track.onLift(track.liftEnd() + 1));
        assertTrue(track.onLift(track.length() + 1), "the second lap climbs the lift again");
    }

    @Test
    void coasterSpeedComesFromTheHeight() {
        var track = track();
        assertEquals(3.5, track.speed(track.liftEnd() / 2), 1e-9);    // chain lift
        double fastest = 0, at = 0;
        for (double d = track.liftEnd(); d < track.length() - 10; d += .5) {
            double v = track.speed(d);
            assertTrue(v >= 3 - 1e-9 && v <= 15 + 1e-9);
            if (v > fastest) { fastest = v; at = d; }
        }
        assertTrue(fastest > 12, "top speed " + fastest);
        assertTrue(track.point(at).y() < 8, "fastest near the bottom of the first drop");
        // It brakes into the station at the end.
        assertTrue(track.speed(track.length() * 2 - .2) < 1.5);
    }

    @Test
    void coasterTimeTableIsContinuousAndEndsAtTheStation() {
        var track = track();
        assertTrue(track.duration() > 25 && track.duration() < 90, "duration " + track.duration());
        double previous = 0;
        for (double t = 0; t <= track.duration() + 1; t += .05) {
            double d = track.distanceAt(t);
            assertTrue(d >= previous - 1e-9);
            assertTrue(d - previous <= 15 * .05 + 1e-6, "max one tick of top speed at " + t);
            previous = d;
        }
        assertEquals(track.length() * 2, track.distanceAt(track.duration() + 3), 1e-6);
        var end = track.point(track.distanceAt(track.duration()));
        assertEquals(26, end.x(), .05);
        assertEquals(0, end.z(), .05);
    }

    // ------------------------------------------------------------------ roller rink laps

    private static void skate(LapCounter laps, List<LapCounter.Result> out, long startMs, double seconds,
                              double turns, double radius) {
        int steps = (int) (seconds * 20);
        for (int i = 0; i <= steps; i++) {
            double a = turns * 2 * Math.PI * i / steps;
            out.add(laps.update(startMs + Math.round(i * 50.0), Math.cos(a) * radius, Math.sin(a) * radius));
        }
    }

    @Test
    void lapsAreTimedByTheClock() {
        var laps = new LapCounter(8.5, 15.6, 6000);
        List<LapCounter.Result> results = new ArrayList<>();
        skate(laps, results, 1_000_000, 24.24, 2.02, 12);       // 12 s per lap, a little past the second line
        assertEquals(LapCounter.Result.STARTED, results.getFirst());
        assertEquals(2, results.stream().filter(r -> r == LapCounter.Result.LAP).count());
        assertEquals(2, laps.laps());
        assertEquals(12_000, laps.last(), 60);
        assertEquals(12_000, laps.best(), 60);
        assertEquals("12.0s", LapCounter.format(12_000));
    }

    @Test
    void lapsCountInBothDirectionsAndCuttingThroughTheMiddleRestarts() {
        var laps = new LapCounter(8.5, 15.6, 6000);
        List<LapCounter.Result> results = new ArrayList<>();
        skate(laps, results, 0, 10, -1, 12);                    // clockwise
        assertEquals(1, laps.laps());
        // Half a lap, then a shortcut through the infield.
        results.clear();
        skate(laps, results, 20_000, 5, .5, 12);
        assertEquals(LapCounter.Result.CUT, laps.update(26_000, 0, 3));
        assertEquals(LapCounter.Result.STARTED, laps.update(27_000, 12, 0));
        assertEquals(1, laps.laps());
    }

    @Test
    void tooFastOrTeleportedLapsDoNotCount() {
        var laps = new LapCounter(8.5, 15.6, 6000);
        List<LapCounter.Result> results = new ArrayList<>();
        skate(laps, results, 0, 3, 1, 12);                      // 3 s per lap: impossible on skates
        assertEquals(0, laps.laps());
        laps.update(10_000, 12, 0);
        assertEquals(LapCounter.Result.STARTED, laps.update(10_050, -12, 0));   // a jump across: restart
    }

    // ------------------------------------------------------------------ bumper cars

    @Test
    void carsDriveSteerAndStayInTheArena() {
        var physics = new BumperPhysics(-8.5, -5.5, 8.5, 5.5, Set.of(), 7);
        var car = new BumperPhysics.Car(0, 0, 0, false);
        physics.drive(car, 1, 0, .05);
        assertTrue(car.speed > 0, "accelerates");
        double furthest = 0;
        for (int i = 0; i < 40; i++) {
            physics.drive(car, 1, 0, .05);
            physics.step(List.of(car), .05);
            furthest = Math.max(furthest, car.z);
        }
        assertEquals(5.5 - BumperPhysics.RADIUS, furthest, 1e-9, "stopped by the south wall");
        double yaw = car.yaw;
        physics.drive(car, 1, 1, .5);
        assertTrue(car.yaw > yaw, "D turns right (yaw grows)");
        for (int i = 0; i < 400; i++) {
            physics.drive(car, 1, i % 50 < 25 ? 1 : -1, .05);
            physics.step(List.of(car), .05);
            assertTrue(Math.abs(car.x) <= 8.5 - BumperPhysics.RADIUS + 1e-9);
            assertTrue(Math.abs(car.z) <= 5.5 - BumperPhysics.RADIUS + 1e-9);
        }
    }

    @Test
    void headOnCarsBumpApart() {
        var physics = new BumperPhysics(-8.5, -5.5, 8.5, 5.5, Set.of(), 7);
        var a = new BumperPhysics.Car(-3, 0, -90, false);   // facing +X
        var b = new BumperPhysics.Car(3, 0, 90, true);      // facing -X
        a.speed = b.speed = 5;
        List<BumperPhysics.Bump> bumps = new ArrayList<>();
        for (int i = 0; i < 20 && bumps.isEmpty(); i++) bumps.addAll(physics.step(List.of(a, b), .05));
        assertEquals(1, bumps.size());
        assertTrue(bumps.getFirst().strength() > 8);
        assertTrue(a.vx() < 0 && b.vx() > 0, "knocked back");
        assertTrue(b.x - a.x >= 2 * BumperPhysics.RADIUS - 1e-9);
    }

    @Test
    void parkedBlockCarsAreObstacles() {
        var physics = new BumperPhysics(-8.5, -5.5, 8.5, 5.5, Set.of(BumperPhysics.cell(2, 0)), 7);
        var car = new BumperPhysics.Car(0, 0, -90, false);
        for (int i = 0; i < 40; i++) {
            physics.drive(car, 1, 0, .05);
            physics.step(List.of(car), .05);
            assertTrue(car.x <= 1.5 - BumperPhysics.RADIUS + 1e-6, "never inside the block, x=" + car.x);
        }
        assertEquals(1, BumperPhysics.steerToward(new BumperPhysics.Car(0, 0, 0, true), -5, 0));
    }

    // ------------------------------------------------------------------ default file

    @Test
    void defaultRidesFileHasEveryRideOnItsAnchor() throws Exception {
        var yaml = YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/rides.yml"));
        var zones = YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/zones.yml"));
        for (String id : RidesService.IDS) {
            var cfg = yaml.getConfigurationSection("rides." + id);
            assertNotNull(cfg, id);
            assertEquals(3, cfg.getDoubleList("entrance").size(), id);
            assertEquals(3, cfg.getDoubleList("exit").size(), id);
            assertTrue(zones.contains("anchors." + cfg.getString("anchor")), cfg.getString("anchor"));
        }
    }
}
