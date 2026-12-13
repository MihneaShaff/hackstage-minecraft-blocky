package ro.nibiru.events.programme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.Show;

class ProgrammeTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final String FESTIVAL = """
            shows:
              tigaia: {start: "14:00", minutes: 45, place: foodcourt, title: {ro: Tigaia, en: Tigaia}}
              bad-bunica: {start: "23:45", minutes: 75, place: planets, title: {ro: Bad Bunica, en: Bad Bunica}}
            """;

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(ZONE).toInstant();
    }

    private static List<Timetable.Slot> slots(Map<String, Instant[]> changes, String from, String to) {
        var yaml = YamlConfiguration.loadConfiguration(new StringReader(FESTIVAL));
        var entries = UiTimetable.entries(yaml.getConfigurationSection("shows"), Logger.getAnonymousLogger());
        return UiTimetable.slots(entries, changes, ZONE, at(from), at(to));
    }

    static ProgrammeSpec bundled() {
        return ProgrammeSpec.parse(YamlConfiguration.loadConfiguration(new InputStreamReader(
                ProgrammeTest.class.getResourceAsStream("/programme/programme.yml"), StandardCharsets.UTF_8)));
    }

    @Test
    void aSetThatPassesMidnightIsStillOnAfterIt() {
        var slots = slots(Map.of(), "2026-12-14T00:30", "2026-12-14T00:31");
        assertEquals(1, slots.size());
        assertEquals("bad-bunica", slots.getFirst().act());
        assertTrue(slots.getFirst().live(at("2026-12-14T00:30")));
        assertFalse(slots.getFirst().live(at("2026-12-14T01:00")));
    }

    @Test
    void followsWhatOrganisersChangedInTheMenu() {
        String key = "tigaia@" + at("2026-12-14T14:00").getEpochSecond();
        var moved = Map.of(key, new Instant[]{at("2026-12-14T12:10"), at("2026-12-14T12:55")});
        assertEquals("tigaia", slots(moved, "2026-12-14T12:20", "2026-12-14T12:21").getFirst().act());
        assertTrue(slots(moved, "2026-12-14T14:10", "2026-12-14T14:11").isEmpty());
        // Ending an act early keeps its key, so the stage knows it is the same run.
        var shorter = Map.of(key, new Instant[]{at("2026-12-14T14:00"), at("2026-12-14T14:20")});
        assertEquals(slots(Map.of(), "2026-12-14T14:10", "2026-12-14T14:11").getFirst().key(),
                slots(shorter, "2026-12-14T14:10", "2026-12-14T14:11").getFirst().key());
    }

    @Test
    void everyBundledActHasAStageWithAFrontAndALook() {
        ProgrammeSpec spec = bundled();
        assertEquals(8, spec.acts().size());
        assertTrue(spec.stages().get(ProgrammeService.MAIN).main());
        var looks = new HashSet<String>();
        for (var act : spec.acts().values()) {
            assertFalse(act.model().isBlank(), act.id());
            assertTrue(looks.add(act.model()), act.id());
            assertTrue(act.hello().size() > 1 && act.talk().size() >= 4 && !act.bye().isEmpty(), act.id());
        }
        for (var stage : spec.stages().values()) assertEquals(3, stage.mark("nowhere").length, stage.id());
    }

    @Test
    void anUnknownActGetsTheStandIn() {
        var act = bundled().act("artist-nou", "Artist nou");
        assertEquals("Artist nou", act.name());
        assertFalse(act.shows().isEmpty());
    }

    @Test
    void showsUseTheRigOfTheStageTheyAreOn() {
        var spec = bundled();
        var show = new Show("x", "X", 100, List.of(
                new Cue(0, "sound", Map.of("sound", "nibiru:music.x", "_music_ms", 0.0, "volume", 1.0)),
                new Cue(1, "fixture", Map.of("target", "act-heads", "action", "on")),
                new Cue(2, "fixture", Map.of("target", "act-sky", "action", "launch")),
                new Cue(3, "fixture", Map.of("target", "runway-fire", "action", "fire")),
                new Cue(4, "blackout", Map.of())), "x");
        var beach = StageFit.fit(show, spec.stages().get("beach"));
        assertEquals(2, beach.cues().size());
        assertEquals("prog_beach", beach.cues().getFirst().string("anchor").orElseThrow());
        assertEquals(List.of("beach-heads"), beach.cues().getLast().strings("targets"));
        assertEquals(5, StageFit.fit(show, spec.stages().get("arena")).cues().size());
    }

    @Test
    void sectionsGiveThePlaceAndTheMove() {
        var sections = Map.of("intro", 1, "verse", 5, "hook", 9);
        assertEquals("intro", Performance.section(sections, 4));
        assertEquals("verse", Performance.section(sections, 8));
        assertEquals("hook", Performance.section(sections, 30));
        assertEquals("hype", ProgrammeSpec.Part.of("drop2", false).move());
        assertEquals("booth", ProgrammeSpec.Part.of("drop2", true).mark());
    }
}
