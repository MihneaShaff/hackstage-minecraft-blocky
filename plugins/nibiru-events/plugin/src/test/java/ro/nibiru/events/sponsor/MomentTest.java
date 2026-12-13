package ro.nibiru.events.sponsor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MomentTest {

    @Test
    void bundledMomentsLastTwentyToFortySeconds() {
        var spec = MomentSpec.parse(YamlConfiguration.loadConfiguration(new InputStreamReader(
                MomentTest.class.getResourceAsStream("/programme/moments.yml"), StandardCharsets.UTF_8)));
        assertEquals(5, spec.moments().size());
        for (var m : spec.moments().values()) {
            int seconds = (m.length() + 60 * (m.hello().size() + m.bye().size() + 1)) / 20 + 4;
            assertTrue(seconds >= 20 && seconds <= 40, m.id() + " " + seconds);
            assertEquals(m.most(), m.points(1000));
        }
    }

    @Test
    void aWrongMechanicIsNamed() {
        var yaml = YamlConfiguration.loadConfiguration(new StringReader("moments: {x: {brand: demo-x, mechanic: rian}}"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> MomentSpec.parse(yaml)).getMessage().contains("'x'"));
    }

    @Test
    void theReportCountsOnlyThisBrandAndThisDay() {
        var lines = List.of(
                line("2026-12-13", "sponsor.final", null, "demo-a", 4, 3, 20, 12),
                line("2026-12-13", "sponsor.final", null, "demo-a", 2, 1, 5, 5),
                line("2026-12-13", "sponsor.final", null, "demo-b", 9, 9, 9, 9),
                line("2026-12-12", "sponsor.final", null, "demo-a", 9, 9, 9, 9),
                line("2026-12-13", "sponsor.participare", "p1", "demo-a", 0, 0, 3, 3),
                line("2026-12-13", "sponsor.participare", "p1", "demo-a", 0, 0, 3, 3),
                "{\"event\":\"sponsor.fin");
        var m = MomentMetrics.compute(lines, LocalDate.parse("2026-12-13")::equals, ZoneId.of("Europe/Bucharest"), "demo-a");
        assertEquals(2, m.moments());
        assertEquals(1, m.participants());
        assertEquals(17, m.points());
        assertArrayEquals(new int[]{2, 6, 4, 25}, m.byMoment().get("ploaie"));
        assertTrue(m.html().contains("ploaie") && m.markdown().contains("| ploaie | 2 | 6 | 4 | 25 |"));
        assertEquals("", MomentMetrics.compute(List.of(), d -> true, ZoneId.of("UTC"), "demo-a").html());
    }

    private static String line(String day, String event, String player, String brand, int present, int took, int caught, int points) {
        return "{\"ts\":\"" + day + "T10:00:00Z\",\"event\":\"" + event + "\"," + (player == null ? "" : "\"player\":\"" + player + "\",")
                + "\"props\":{\"brand\":\"" + brand + "\",\"moment\":\"ploaie\",\"jucatori\":" + present + ",\"participanti\":" + took
                + ",\"prinse\":" + caught + ",\"puncte\":" + points + "}}";
    }
}
