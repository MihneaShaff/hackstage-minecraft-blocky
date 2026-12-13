package ro.nibiru.skate;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class LineTest {

    /** Every NPC path of skate.json: five laps on the surface, no jumps in position, with tricks. */
    @Test
    void npcsRideTheirPaths() {
        Park park = BoardTest.PARK;
        assertFalse(park.paths.isEmpty());
        park.paths.forEach((name, path) -> {
            Line line = new Line(park, path, 5.6, new Random(3));
            double time = 0, longest = 0;
            int airs = 0, flips = 0;
            boolean flipping = false;
            while (time < line.length() / 4 * 5) {
                double x = line.x, y = line.y, z = line.z;
                line.advance(.05);
                time += .05;
                assertTrue(park.rideable(line.x, line.z), name + " in a wall at " + line.x + " " + line.z);
                assertTrue(line.y >= park.height(line.x, line.z) - .12, name + " under the surface at " + line.x + " " + line.y + " " + line.z);
                longest = Math.max(longest, Math.sqrt(Math.pow(line.x - x, 2) + Math.pow(line.y - y, 2) + Math.pow(line.z - z, 2)));
                if (line.landed) airs++;
                if (line.stance.flip != null && !flipping) flips++;
                flipping = line.stance.flip != null;
            }
            System.out.printf("%s: %.0f m, %d airs, %d flips, longest move %.2f m%n", name, line.length(), airs, flips, longest);
            assertTrue(longest < .75, name + " jumps " + longest + " m in a tick");
            assertTrue(airs > 3 && flips > 0, name + " never does a trick");
        });
    }
}
