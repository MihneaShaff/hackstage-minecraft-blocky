package ro.nibiru.events.openstage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.events.openstage.BeatJudge.Hit;

class OpenStageTest {

    private static YamlConfiguration bundled(String path) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(OpenStageTest.class.getResourceAsStream(path), StandardCharsets.UTF_8));
    }

    @Test
    void clicksAreJudgedByTheNearestBeatAndOnlyOnce() {
        BeatJudge judge = new BeatJudge(500);
        assertEquals(Hit.PERFECT, judge.judge(1040));
        assertEquals(Hit.IGNORED, judge.judge(1060));
        assertEquals(Hit.GOOD, judge.judge(1380));
        assertEquals(Hit.MISS, judge.judge(2240));
        assertEquals(800, new BeatJudge(400).beatMillis());
        assertTrue(judge.onBeat(2100));
        assertFalse(judge.onBeat(2250));
    }

    @Test
    void hammeringTheButtonIsWorseThanPlaying() {
        double beat = 60_000 / 96.0;
        assertTrue(play(beat, beat / 8, 0).score() < 45, "spam " + play(beat, beat / 8, 0).score());
        assertTrue(play(beat, beat, 40).score() >= 70, "player " + play(beat, beat, 40).score());
    }

    /** 80 seconds of clicks, one every {@code step} ms. */
    private static ShowScore.Result play(double beat, double step, double late) {
        BeatJudge judge = new BeatJudge(beat);
        ShowScore score = new ShowScore();
        double next = beat / 2 + step;
        if (late > 0) next = beat + late;
        for (int second = 1; second <= 80; second++) {
            for (; next < second * 1000; next += step) score.note(judge.judge(next));
            score.second();
        }
        return score.result((int) (80_000 / beat), 7);
    }

    @Test
    void aGreatShowGetsFiveStarsAndAnEmptyStageOne() {
        double beat = 60_000 / 96.0;
        BeatJudge judge = new BeatJudge(beat);
        ShowScore great = new ShowScore();
        ShowScore nothing = new ShowScore();
        String[] kinds = {"a", "b", "c", "d", "e", "f", "pose"};
        for (int second = 0; second < 80; second++) {
            for (double t = Math.ceil(second * 1000 / beat) * beat; t < (second + 1) * 1000; t += beat) great.note(judge.judge(t + 30));
            if (second % 2 == 0) great.effect(kinds[second / 2 % 7], true);
            great.second();
            nothing.second();
        }
        assertEquals(5, great.result(128, 7).stars());
        assertEquals(0, nothing.result(128, 7).tip(60) / 10);
        assertEquals(1, nothing.result(128, 7).stars());
        assertTrue(great.result(128, 7).tip(60) <= 60);
    }

    @Test
    void theBundledFileIsValidAndEverySongExists() {
        ShowSpec spec = ShowSpec.parse(bundled("/programme/yourshow.yml"));
        var tracks = bundled("/programme/tracks.yml");
        spec.songs().keySet().forEach(id -> assertTrue(tracks.contains("tracks." + id), id));
        assertEquals(3, spec.instruments().size());
        assertEquals(6, spec.tools().size());
        assertTrue(spec.tipMost() < spec.price(), "a show has to cost something");
        assertFalse(spec.look("drop2").isEmpty());
        for (int stars = 1; stars <= 5; stars++) assertNotNull(spec.words().get("stars-" + stars));
        spec.songs().values().forEach(s -> {
            for (int step = -4; step < 14; step++) assertTrue(s.pitch(step) >= 0.5f && s.pitch(step) <= 2f);
        });
    }

    @Test
    void aFastFlashIsRefused() {
        var yaml = YamlConfiguration.loadConfiguration(new StringReader("""
                instruments: {x: {name: X}}
                songs: {a: {key: A}}
                tools: {bad: {cooldown: 1s, variants: [[{target: act-flash, action: flash}]]}}
                """));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> ShowSpec.parse(yaml)).getMessage().contains("bad"));
    }

    @Test
    void theBookRemembersDebtsAndTheBestShowOfEachPlayer(@TempDir Path dir) {
        File file = dir.resolve("yourshow.yml").toFile();
        UUID ana = UUID.randomUUID();
        UUID dan = UUID.randomUUID();
        LocalDate day = LocalDate.of(2026, 12, 13);
        ShowBook book = new ShowBook(file, Logger.getAnonymousLogger());
        book.owe(ana, "Ana", 80);
        assertEquals(1, book.add(day, new ShowBook.Best(ana, "Ana", 60, 3, "Restul", "star")));
        assertEquals(1, book.add(day, new ShowBook.Best(dan, "Dan", 90, 5, "Restul", "star")));
        assertEquals(2, book.add(day, new ShowBook.Best(ana, "Ana", 40, 2, "Auzi?", "star")));

        ShowBook again = new ShowBook(file, Logger.getAnonymousLogger());
        assertEquals(80, again.owed().get(ana).price());
        assertEquals(60, again.best(day, 10).get(1).score());
        assertTrue(again.best(day.plusDays(1), 10).isEmpty());
        again.settle(ana);
        assertTrue(new ShowBook(file, Logger.getAnonymousLogger()).owed().isEmpty());
        assertEquals(1, again.add(day.plusDays(1), new ShowBook.Best(ana, "Ana", 10, 1, "Auzi?", "star")));
    }
}
