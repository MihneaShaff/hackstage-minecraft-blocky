package ro.nibiru.events.activation;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SignatureTest {

    @Test
    void scoreIsARatioCappedAtOne() {
        assertEquals(0, Signature.ratio(0, 12));
        assertEquals(.5, Signature.ratio(6, 12));
        assertEquals(1, Signature.ratio(30, 12));
        assertEquals(0, Signature.ratio(-3, 12));
        assertEquals(0, Signature.ratio(5, 0));
    }

    @Test
    void conveyorPaysOnlyFullBottlesInTheMiddle() {
        assertEquals(-1.6, Signature.Conveyor.position(0), 1e-9);
        assertEquals(0, Signature.Conveyor.position(1000), 1e-9);
        assertEquals(0, Signature.Conveyor.position(3000), 1e-9);
        assertEquals(1, Signature.Conveyor.catchScore(1000, false));
        assertEquals(-1, Signature.Conveyor.catchScore(1000, true));
        assertEquals(-1, Signature.Conveyor.catchScore(200, false));
        // About a quarter of the waves carry an empty bottle.
        long empties = java.util.stream.IntStream.range(0, 20).filter(Signature.Conveyor::emptyWave).count();
        assertTrue(empties >= 4 && empties <= 8, "empties " + empties);
    }

    @Test
    void dispatchStreaksPayDouble() {
        assertEquals(-1, Signature.Dispatch.reward(0));
        assertEquals(1, Signature.Dispatch.reward(1));
        assertEquals(2, Signature.Dispatch.reward(4));
        assertEquals(1, Signature.Dispatch.reward(5));
        assertEquals(2, Signature.Dispatch.reward(8));
    }

    @Test
    void stackSwingsFasterAsTheTowerGrows() {
        assertEquals(-1.18, Signature.Stack.sway(0, 0), 1e-9);
        assertTrue(Signature.Stack.aligned(.3, 0));
        assertFalse(Signature.Stack.aligned(.32, 0));
        assertTrue(Signature.Stack.aligned(.5, .3));
        // The first time the crate passes the middle comes sooner on a higher level.
        assertTrue(firstCentre(4) < firstCentre(0));
    }

    private static int firstCentre(int level) {
        for (int ms = 0; ; ms++) if (Signature.Stack.sway(ms, level) >= 0) return ms;
    }

    @Test
    void studioChecksThePose() {
        assertTrue(Signature.Studio.inFrame(0, 0, false));
        assertFalse(Signature.Studio.inFrame(0, 0, true));
        assertTrue(Signature.Studio.inFrame(1, 10, true));
        assertFalse(Signature.Studio.inFrame(1, -60, true));
        assertTrue(Signature.Studio.inFrame(2, -70, false));
        assertFalse(Signature.Studio.inFrame(2, -20, false));
    }

    @Test
    void studioNeverRewardsHoldingTheStartingPose() {
        for (float pitch : new float[]{-90, -45, 0, 60}) {
            for (boolean crouch : new boolean[]{true, false}) {
                int first = Signature.Studio.request(pitch, crouch, 0);
                int second = Signature.Studio.request(pitch, crouch, 1);
                assertNotEquals(first, second);
                assertFalse(Signature.Studio.inFrame(first, pitch, crouch));
                assertFalse(Signature.Studio.inFrame(second, pitch, crouch));
            }
        }
    }

    @Test
    void everyBrandHasADifferentSignatureGame() throws Exception {
        var yaml = new YamlConfiguration();
        yaml.load(Path.of("src/main/resources/activations.yml").toFile());
        var root = yaml.getConfigurationSection("activations");
        var types = new java.util.HashSet<String>();
        for (String id : root.getKeys(false)) {
            var a = Activation.parse(id, root.getConfigurationSection(id));
            assertTrue(ActivationService.BOOTHS.contains(a.brand()), id);
            assertTrue(types.add(a.type()), "two brands share " + a.type());
            assertTrue(Games.TYPES.contains(a.type()), id);
            assertFalse(a.string("slogan", "").isBlank(), id + " needs a slogan");
            assertTrue(a.string("sign", "").startsWith("route_"), id + " needs a wayfinding sign");
        }
        assertEquals(5, types.size());
    }

    @Test
    void brandDayKeepsStatsLeadersAndTheQuest(@TempDir Path dir) throws Exception {
        var day = LocalDate.of(2026, 7, 10);
        var board = new BrandDay(dir.toFile(), day);
        UUID ana = UUID.randomUUID(), dan = UUID.randomUUID();
        board.record("demo-bulbuc", ana, "Ana", 80, 24);
        board.record("demo-bulbuc", dan, "Dan", 40, 12);
        board.record("demo-bulbuc", ana, "Ana", 60, 0);
        assertEquals(80, board.best("demo-bulbuc", ana));
        assertEquals("Ana 80% • Dan 40%", board.leaders("demo-bulbuc"));
        assertEquals("—", board.leaders("demo-opa"));
        assertFalse(board.claim(ana));
        for (String brand : List.of("demo-transilvampira", "demo-emagie", "demo-ladita", "demo-opa"))
            board.record(brand, ana, "Ana", 10, 5);
        assertTrue(board.remaining(ana).isEmpty());
        assertEquals(4, board.remaining(dan).size());
        assertTrue(board.claim(ana));
        assertFalse(board.claim(ana), "the bonus is paid once a day");
        board.save();

        // The organizer report has aggregates only, no player ids or names.
        String report = Files.readString(dir.resolve("report-2026-07-10.yml"));
        assertFalse(report.contains(ana.toString()) || report.contains("Ana"));
        var totals = YamlConfiguration.loadConfiguration(dir.resolve("report-2026-07-10.yml").toFile());
        assertEquals(3, totals.getInt("demo-bulbuc.plays"));
        assertEquals(2, totals.getInt("demo-bulbuc.unique"));
        assertEquals(60.0, totals.getDouble("demo-bulbuc.average-percent"));
        assertEquals(36, totals.getInt("demo-bulbuc.points"));

        var again = new BrandDay(dir.toFile(), day);
        assertEquals(80, again.best("demo-bulbuc", ana));
        assertFalse(again.claim(ana));
        assertTrue(again.stats("demo-bulbuc").contains("3 jocuri"));
    }
}
