package ro.nibiru.events.cinematic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CrowdLayoutTest {

    @Test
    void gridIsCentredAndRowsGoBack() {
        List<double[]> spots = CrowdLayout.grid(12, 3, 2, 0, 1);
        assertEquals(12, spots.size());
        double sum = 0;
        for (double[] s : spots.subList(0, 4)) {
            assertEquals(0, s[1], 1e-9, "first row on the anchor");
            sum += s[0];
        }
        assertEquals(0, sum, 1e-9, "first row centred");
        assertEquals(-2, spots.get(4)[1], 1e-9);
        assertEquals(-4, spots.get(8)[1], 1e-9);
    }

    @Test
    void layoutsAreRepeatableForTheSameSeed() {
        List<double[]> a = CrowdLayout.scatter(20, 8, 1.2, 42);
        List<double[]> b = CrowdLayout.scatter(20, 8, 1.2, 42);
        for (int i = 0; i < a.size(); i++) {
            assertArrayEquals(a.get(i), b.get(i), 1e-12);
        }
        List<double[]> g1 = CrowdLayout.grid(10, 2, 1.8, 0.4, 3);
        List<double[]> g2 = CrowdLayout.grid(10, 2, 1.8, 0.4, 3);
        assertArrayEquals(g1.get(7), g2.get(7), 1e-12);
    }

    @Test
    void scatterStaysInsideTheDiscWithRoomBetween() {
        List<double[]> spots = CrowdLayout.scatter(12, 8, 1.2, 9);
        assertEquals(12, spots.size());
        for (int i = 0; i < spots.size(); i++) {
            assertTrue(Math.hypot(spots.get(i)[0], spots.get(i)[1]) <= 8 + 1e-9);
            for (int j = i + 1; j < spots.size(); j++) {
                double d = Math.hypot(spots.get(i)[0] - spots.get(j)[0], spots.get(i)[1] - spots.get(j)[1]);
                assertTrue(d >= 1.2, "dancers " + i + " and " + j + " overlap");
            }
        }
    }

    @Test
    void beatsComeFromTheClock() {
        assertEquals(0, CrowdLayout.beat(1000, 1000, 128), 1e-9);
        assertEquals(2, CrowdLayout.beat(0, 937, 128), 0.01); // 128 BPM = 468.75 ms per beat
        assertEquals(-1, CrowdLayout.beat(1000, 500, 120), 1e-9);
        assertEquals(0, CrowdLayout.crossed(0.1, 0.9));
        assertEquals(1, CrowdLayout.crossed(0.9, 1.05));
        assertEquals(3, CrowdLayout.crossed(0.5, 3.2), "a slow tick crosses several beats");
        assertEquals(1, CrowdLayout.crossed(-0.2, 0.1), "beat 0 counts");
    }
}
