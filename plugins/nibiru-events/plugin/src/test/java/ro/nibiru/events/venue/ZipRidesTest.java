package ro.nibiru.events.venue;

import java.io.File;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Where the rider hangs and how the clock moves them. */
class ZipRidesTest {
    /** A seated player, from the hips (the seat entity) up: eyes, and the top of the hat. */
    private static final double EYES = 1.62-.6, HAT = 1.905-.6;

    private static List<ZipRides.Spec> lines() {
        return ZipRides.read(YamlConfiguration.loadConfiguration(new File("src/main/resources/ziplines.yml")));
    }

    @Test void shippedLines() {
        var lines = lines();
        assertEquals(List.of("west","east","beach"), lines.stream().map(l -> l.cable().id()).toList());
        assertEquals(Cable.LINES, lines.stream().filter(l -> l.venue().equals("ziplines")).map(ZipRides.Spec::cable).toList());
        assertTrue(lines.getLast().rope());
        assertFalse(lines.getFirst().rope());
    }

    @Test void riderHangsStraightUnderTheCable() {
        for (var line : lines()) {
            Cable c = line.cable();
            for (double d=c.board(); d<=c.arrive(); d+=.5) {
                Cable.Point rope = c.at(d), seat = c.seat(d);
                assertEquals(rope.x(), seat.x());
                assertEquals(rope.z(), seat.z());
                // The hat stays under the spreader bar (23 units), the carriage (27) and the cable (31).
                assertTrue(seat.y()+HAT < seat.y()+23/16.0);
                assertEquals(31/16.0, rope.y()-seat.y(), 1e-9);
                assertTrue(rope.y()-(seat.y()+EYES) > .9, "eyes well under the cable");
            }
        }
    }

    @Test void looksAlongTheCableAndDownItsSlope() {
        for (var line : lines()) {
            Cable c = line.cable();
            double yaw = Math.toRadians(c.yaw()), pitch = Math.toRadians(c.pitch());
            Cable.Point a = c.at(0), b = c.at(10);
            assertEquals(-Math.sin(yaw)*Math.cos(pitch), (b.x()-a.x())/10, 1e-6);
            assertEquals(-Math.sin(pitch), (b.y()-a.y())/10, 1e-6);
            assertEquals(Math.cos(yaw)*Math.cos(pitch), (b.z()-a.z())/10, 1e-6);
            // The model's carriage is drawn 6 degrees down.
            assertEquals(6, c.pitch(), 1.2);
        }
        assertEquals(0, lines().getLast().cable().yaw());
    }

    /** At no moment does the harness (with the legs of the rider) share space with one of the two platforms. */
    @Test void harnessNeverTouchesAPlatform() {
        for (var line : lines()) {
            Cable c = line.cable();
            double flat = Math.hypot(c.endX()-c.x(), c.endZ()-c.z());
            double ux = (c.endX()-c.x())/flat, uz = (c.endZ()-c.z())/flat;
            for (double d=c.board(); d<=c.arrive(); d+=.1) {
                Cable.Point seat = c.seat(d);
                for (double along=-.3; along<=.8; along+=.1) for (double side=-.65; side<=.65; side+=.1) {
                    double x = seat.x()+ux*along-uz*side, z = seat.z()+uz*along+ux*side, low = seat.y()-Cable.SEAT;
                    boolean over = c.startDeck((int)Math.floor(x),(int)Math.floor(z)) && low < c.y()
                            || c.endDeck((int)Math.floor(x),(int)Math.floor(z)) && low < c.endY();
                    assertFalse(over, c.id()+" at "+d);
                }
            }
            // Still within reach of somebody standing on the platform.
            assertTrue(c.board() < 4.5 && c.length()-c.arrive() < 5, c.id());
        }
    }

    @Test void clockDrivesTheRide() {
        for (var line : lines()) {
            Cable c = line.cable();
            var run = new ZipRun(c);
            assertEquals(c.board(), run.distance(-1));
            assertEquals(c.board(), run.distance(ZipRun.HOLD));
            assertEquals(c.arrive(), run.distance(run.seconds()), 1e-6);
            assertEquals(c.arrive(), run.distance(999), 1e-6);
            assertTrue(run.seconds() > 8 && run.seconds() < 16, c.id()+" "+run.seconds());
            for (double t=0; t<run.seconds(); t+=.05) {
                double step = run.distance(t+.05)-run.distance(t);
                assertTrue(step >= 0 && step <= Cable.MAX_SPEED*.05+1e-6);
                // No jolts: speed changes by less than a block per second from one tick to the next.
                if (run.distance(t+.05) < c.arrive()) assertEquals(step, run.distance(t)-run.distance(t-.05), .05);
            }
        }
    }

    @Test void lateTicksAreSmoothedButNeverLost() {
        double time = 0, clock = 0;
        var gaps = new double[]{.05,.061,.039,.05,.12,.03,.03,.05};
        for (int i=0; i<200; i++) {
            clock += gaps[i%gaps.length];
            double next = ZipRun.follow(time, clock);
            assertTrue(next-time >= .03 && next-time <= .07);
            time = next;
        }
        assertEquals(clock, time, .1);
        // A clock that is moved (clock.offset) in the middle of a ride does not throw the rider.
        assertEquals(1.07, ZipRun.follow(1, 5000), 1e-9);
        assertEquals(1.03, ZipRun.follow(1, -5000), 1e-9);
    }

    @Test void badLinesAreRefused() throws Exception {
        for (String bad : List.of("start: [0, 90, 0]", "start: [0, 90, 0]\n    end: [0, 95, 50]",
                "start: [0, 90, 0]\n    end: [5, 80, 0]", "start: [0, 90, 0]\n    end: [50, 80, 0]\n    height: 0")) {
            var yml = new YamlConfiguration();
            yml.loadFromString("lines:\n  x:\n    "+bad+"\n");
            assertThrows(IllegalArgumentException.class, () -> ZipRides.read(yml), bad);
        }
        assertTrue(ZipRides.read(new YamlConfiguration()).isEmpty());
    }
}
