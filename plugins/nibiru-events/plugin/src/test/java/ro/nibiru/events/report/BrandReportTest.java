package ro.nibiru.events.report;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Campaign report on a synthetic analytics folder (src/test/resources/report/analytics, two days, Bucharest time). */
class BrandReportTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final List<String> BRANDS = List.of("demo-bulbuc", "demo-opa");
    private static final Map<String, String> ACTIVATIONS = Map.of("bulbuc-shake", "demo-bulbuc", "opa-selfie", "demo-opa");

    private static Path folder() throws Exception {
        return Path.of(BrandReportTest.class.getResource("/report/analytics").toURI());
    }

    private static Map<String, CampaignMetrics.BrandMetrics> metrics(ReportPeriod period) throws Exception {
        List<String> lines = CampaignMetrics.lines(CampaignMetrics.files(folder(), period));
        return CampaignMetrics.compute(lines, period, ZONE, BRANDS, ACTIVATIONS);
    }

    @Test
    void computesTheCampaignNumbers() throws Exception {
        CampaignMetrics.BrandMetrics m = metrics(ReportPeriod.allTime()).get("demo-bulbuc");
        assertEquals(3, m.players());
        assertEquals(4, m.plays());
        assertEquals(1, m.repeatPlayers());
        assertEquals(3, m.completions(), "an old line without 'complet' counts when it has a score");
        assertEquals(.75, m.completionRate(), 1e-9);
        assertEquals(.5375, m.averageScore(), 1e-9);
        assertEquals(.9, m.bestScore());
        assertEquals(55, m.points());
        assertTrue(m.dwellTracked());
        assertEquals(420, m.dwellSeconds());
        assertEquals(210, m.averageDwellSeconds(), 1e-9);
        assertEquals(130 / 3.0, m.averagePlaySeconds(), 1e-9);
        assertEquals(2, m.impressions());
        assertEquals(2, m.impressionPlayers());
        assertEquals(1, m.intros(), "zona corner-bulbuc maps to demo-bulbuc");
        assertEquals(1, m.npcTalks());
        assertEquals(1, m.questCompletionsHere());
        assertEquals(2, m.questPlayers(), "brand.quest and puncte.castig with sursa brand-quest both count");
        assertEquals(LocalDate.of(2026, 7, 17), m.firstDay());
        assertEquals(LocalDate.of(2026, 7, 18), m.lastDay());
    }

    @Test
    void hoursAreLocalAndTheLeaderboardIsSorted() throws Exception {
        CampaignMetrics.BrandMetrics m = metrics(ReportPeriod.allTime()).get("demo-bulbuc");
        assertEquals(2, m.hours()[13], "10:00Z is 13:00 in Bucharest in July");
        assertEquals(List.of(13, 10, 14), m.peakHours());
        assertEquals(new CampaignMetrics.Day(3, 2), m.daily().get(LocalDate.of(2026, 7, 17)));
        assertEquals(new CampaignMetrics.Day(1, 1), m.daily().get(LocalDate.of(2026, 7, 18)));
        assertEquals(2, m.heat().get(LocalDate.of(2026, 7, 17))[13]);
        List<CampaignMetrics.Leader> top = m.top();
        assertEquals(3, top.size());
        assertEquals("Ana", top.get(0).name());
        assertEquals(.9, top.get(0).best());
        assertEquals(2, top.get(0).plays());
        assertNull(top.get(1).name(), "player C never carried a name");
        assertEquals("Bob", top.get(2).name());
    }

    @Test
    void otherBrandsAndBrokenLinesStayOut() throws Exception {
        Map<String, CampaignMetrics.BrandMetrics> all = metrics(ReportPeriod.allTime());
        assertEquals(List.of("demo-bulbuc", "demo-opa"), List.copyOf(all.keySet()));
        CampaignMetrics.BrandMetrics opa = all.get("demo-opa");
        assertEquals(1, opa.players());
        assertEquals(1, opa.plays());
        assertEquals(0, opa.completionRate());
        assertFalse(opa.dwellTracked());
    }

    @Test
    void periodLimitsTheFilesAndLines() throws Exception {
        Instant now = Instant.parse("2026-07-18T12:00:00Z");
        ReportPeriod lastDay = ReportPeriod.parse("1", now, ZONE);
        assertEquals(1, CampaignMetrics.files(folder(), lastDay).size(), "notes.txt and older days are skipped");
        CampaignMetrics.BrandMetrics m = metrics(lastDay).get("demo-bulbuc");
        assertEquals(1, m.plays());
        assertEquals(1, m.players());
        ReportPeriod first = ReportPeriod.parse("--to 2026-07-17", now, ZONE);
        assertEquals(3, metrics(first).get("demo-bulbuc").plays());
    }

    @Test
    void parsesPeriods() {
        Instant now = Instant.parse("2026-07-18T22:30:00Z"); // already 19 July in Bucharest
        assertEquals(ReportPeriod.allTime(), ReportPeriod.parse("", now, ZONE));
        assertEquals(ReportPeriod.allTime(), ReportPeriod.parse("all", now, ZONE));
        ReportPeriod week = ReportPeriod.parse("7", now, ZONE);
        assertEquals(LocalDate.of(2026, 7, 13), week.from());
        assertEquals(LocalDate.of(2026, 7, 19), week.to());
        assertEquals("_7z", week.suffix());
        ReportPeriod range = ReportPeriod.parse("--from 2026-07-15 --to 2026-07-17", now, ZONE);
        assertEquals("_2026-07-15_2026-07-17", range.suffix());
        assertTrue(range.contains(LocalDate.of(2026, 7, 17)));
        assertFalse(range.contains(LocalDate.of(2026, 7, 18)));
        assertThrows(IllegalArgumentException.class, () -> ReportPeriod.parse("0", now, ZONE));
        assertThrows(IllegalArgumentException.class, () -> ReportPeriod.parse("--from 17.07.2026", now, ZONE));
        assertThrows(IllegalArgumentException.class, () -> ReportPeriod.parse("--from 2026-07-18 --to 2026-07-17", now, ZONE));
    }

    @Test
    void aiAnswerIsParsedAndChecked() throws Exception {
        CampaignMetrics.BrandMetrics m = metrics(ReportPeriod.allTime()).get("demo-bulbuc");
        Map<String, String> facts = Summary.facts(m, "Bulbuc", "Bulbuc Shake");
        Summary ok = Summary.parse("REZUMAT:\nAu jucat 3 jucatori, 4 partide.\n\nRECOMANDARI:\n- Pune un al doilea ecran.\n- Premiaza 2 jucatori.", "ai");
        assertNotNull(ok);
        assertEquals("Au jucat 3 jucatori, 4 partide.", ok.text());
        assertEquals(2, ok.recommendations().size());
        assertTrue(Summary.onlyKnownNumbers(ok, facts));
        Summary invented = Summary.parse("REZUMAT:\nAu jucat 4321 de jucatori.\nRECOMANDARI:\n- Nimic.", "ai");
        assertFalse(Summary.onlyKnownNumbers(invented, facts));
        assertNull(Summary.parse("Un text fara format.", "ai"));
        assertEquals("Esti in sir", Summary.parse("REZUMAT: Ești în șir\nRECOMANDARI:\n- x", "ai").text(), "no diacritics");
        Summary template = Summary.template(m, "Bulbuc");
        assertEquals("sablon", template.source());
        assertFalse(template.text().isBlank());
    }

    @Test
    void claudeRequestAndResponse() {
        String body = ClaudeClient.body("claude-opus-5-5", "medium", "sistem", "date");
        assertTrue(body.contains("\"model\":\"claude-opus-5-5\""));
        assertTrue(body.contains("\"effort\":\"medium\""));
        assertTrue(body.contains("\"fallbacks\":\"default\""));
        assertFalse(body.contains("thinking"));
        assertFalse(body.contains("temperature"));
        assertDoesNotThrow(() -> assertEquals("ab", ClaudeClient.text("""
                {"stop_reason":"end_turn","content":[{"type":"thinking","thinking":""},{"type":"text","text":"a"},{"type":"text","text":"b"}]}""")));
        assertThrows(IOException.class, () -> ClaudeClient.text("{\"stop_reason\":\"refusal\",\"content\":[]}"));
        assertThrows(IOException.class, () -> ClaudeClient.text("{\"stop_reason\":\"max_tokens\",\"content\":[{\"type\":\"text\",\"text\":\"a\"}]}"));
        assertThrows(IOException.class, () -> ClaudeClient.text("{\"stop_reason\":\"end_turn\",\"content\":[]}"));
    }

    @Test
    void rendersSelfContainedHtmlAndMarkdown() throws Exception {
        CampaignMetrics.BrandMetrics m = metrics(ReportPeriod.allTime()).get("demo-bulbuc");
        ReportRenderer.Header header = new ReportRenderer.Header("Bulbuc <Demo>", "#3c7bff", "Bulbuc Shake", "2026-07-19 10:00", "Europe/Bucharest");
        Summary s = Summary.template(m, "Bulbuc");
        String html = ReportRenderer.html(m, header, s, id -> null);
        assertTrue(html.startsWith("<!DOCTYPE html>"));
        assertTrue(html.contains("<svg"), "daily chart and heatmap are inline SVG");
        assertFalse(html.contains("<script"));
        assertFalse(html.contains("http://") || html.contains("https://"), "no external resources");
        assertTrue(html.contains("Bulbuc &lt;Demo&gt;"), "names are escaped");
        assertTrue(html.contains("Ana"));
        String md = ReportRenderer.markdown(m, header, s, id -> null);
        assertTrue(md.contains("Ana"));
        assertTrue(md.contains("Bob"));
    }
}
