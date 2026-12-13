package ro.nibiru.circus;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class CircusTest {

    private final Flight.Field tent = Flight.Field.of(Layout.read("circus"));

    private Flight shot(double yaw, double elevation, double power) {
        return new Flight(tent, yaw, elevation, power);
    }

    @Test
    void perfectShotFollowsTheContract() {
        Flight f = shot(180, 45, Flight.PERFECT);
        for (int i = 0; i <= 20; i++) {
            double t = i / 20.0;
            Flight.Point p = f.at(t * Flight.SECONDS * .999), a = tent.muzzle(), b = tent.target();
            t *= .999;
            assertEquals(a.y() + (b.y() - a.y()) * t + 25.5 * t * (1 - t), p.y(), .01);
            assertEquals(a.z() + (b.z() - a.z()) * t, p.z(), .01);
        }
        assertEquals(Flight.SECONDS, f.seconds(), .02);
        assertEquals(Flight.End.NET, f.end());
        assertEquals(6, f.hoopPoints());
        assertEquals(3, f.landingPoints());
        assertEquals(9, f.total());
        assertTrue(f.bumps().isEmpty());
        assertEquals(.2 * Flight.SECONDS, f.hoop(0), .02);
        assertEquals(.8 * Flight.SECONDS, f.hoop(2), .02);
    }

    @Test
    void landingRings() {
        // A little more or less power walks along the net: gold, pink, cyan, then next to it.
        assertEquals(3, shot(180, 45, .82).landingPoints());
        assertEquals(2, shot(180, 45, .87).landingPoints());
        assertEquals(1, shot(180, 45, .92).landingPoints());
        assertEquals(0, shot(180, 45, .6).landingPoints());
    }

    @Test
    void hoopsScoreOneTwoThree() {
        Flight weak = shot(180, 45, 0);
        assertEquals(Flight.End.DECK, weak.end());
        assertEquals(0, weak.landingPoints());
        assertTrue(weak.hoop(2) < 0);
        Flight low = shot(180, 33, Flight.PERFECT);
        assertTrue(low.total() < 9);
        int sum = 0;
        for (int i = 0; i < 3; i++) if (low.hoop(i) >= 0) sum += i + 1;
        assertEquals(sum, low.hoopPoints());
        // Far to the side every hoop is further than two blocks away.
        assertTrue(shot(172, 45, 1).hoop(2) < 0);
    }

    @Test
    void everyShotStaysInTheLaneAndEnds() {
        for (double yaw = 172; yaw <= 188; yaw += 2)
            for (double up = Flight.LOW; up <= Flight.HIGH; up += 2.5)
                for (double power = 0; power <= 1; power += .1) {
                    Flight f = shot(yaw, up, power);
                    String name = yaw + " " + up + " " + power;
                    assertTrue(f.seconds() < 5 && f.bumps().size() < 4, name);
                    Flight.Point was = f.at(0);
                    for (double t = 0; t <= f.seconds() + .5; t += .05) {
                        Flight.Point p = f.at(t);
                        assertTrue(p.x() >= -267 && p.x() <= -259.4, name);
                        assertTrue(p.y() >= 80.8 && p.y() <= tent.ceiling(p.x(), p.z()) + .3, name + " " + p);
                        assertTrue(p.z() > 113, name + " " + p);
                        // No jump a rider would feel.
                        assertTrue(Math.abs(p.y() - was.y()) < 1.6 && Math.abs(p.z() - was.z()) < 1.2, name);
                        was = p;
                    }
                }
    }

    @Test
    void lookTurnsTheBarrel() {
        assertEquals(180, Flight.aimYaw(-180), 1e-9);
        assertEquals(188, Flight.aimYaw(-120), 1e-9);
        assertEquals(172, Flight.aimYaw(90), 1e-9);
        assertEquals(45, Flight.aimElevation(-20), 1e-9);
        assertEquals(Flight.HIGH, Flight.aimElevation(-90), 1e-9);
        assertEquals(Flight.LOW, Flight.aimElevation(30), 1e-9);
        assertEquals(0, Flight.charge(0));
        assertEquals(1, Flight.charge(.9), 1e-9);
    }

    @Test
    void dailyLimit() {
        LocalDate today = LocalDate.of(2026, 12, 13);
        String saved = null;
        assertEquals(9, Daily.allowed(saved, today, 9, 30));
        saved = Daily.after(saved, today, 9);
        saved = Daily.after(saved, today, 18);
        assertEquals(27, Daily.used(saved, today));
        assertEquals(3, Daily.allowed(saved, today, 9, 30));
        saved = Daily.after(saved, today, 3);
        assertEquals(0, Daily.allowed(saved, today, 9, 30));
        assertEquals(9, Daily.allowed(saved, today.plusDays(1), 9, 30));
        assertEquals("2026-12-14 5", Daily.after(saved, today.plusDays(1), 5));
        assertEquals(0, Daily.used("nonsens", today));
    }

    @Test
    void hammerAndTrapeze() {
        assertEquals(0, Swing.marker(0, 0), 1e-9);
        assertEquals(1, Swing.marker(0, .95), 1e-9);
        assertEquals(3, Swing.strength(.5, .55));
        assertEquals(2, Swing.strength(.5, .65));
        assertEquals(1, Swing.strength(.1, .65));
        assertEquals(2, Swing.hammerPoints(3, 0));
        assertEquals(5, Swing.hammerPoints(3, 9));
        assertTrue(Swing.period(1) < Swing.period(0));
        double height = Swing.START;
        for (int i = 0; i < 20; i++) height = Swing.pushed(height, 0);
        assertEquals(Swing.TOP, height);
        assertEquals(3, Swing.trapezePoints(height));
        assertTrue(Swing.pushed(height, Swing.ROUND / 4) < height);
    }
}
