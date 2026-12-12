package ro.nibiru.events.hypeplay;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.events.hypeplay.HallPlan.Pos;
import ro.nibiru.events.hypeplay.Round.Game;

class HypePlayTest {
    @TempDir Path temp;

    @Test void matchingSideSavesForEitherKeeper() {
        for (boolean left : new boolean[]{true,false}) {
            org.junit.jupiter.api.Assertions.assertFalse(Round.goal(left,left));
            org.junit.jupiter.api.Assertions.assertTrue(Round.goal(left,!left));
        }
    }

    @Test
    void backupSurvivesRelocationAndCannotBeOverwritten() throws Exception {
        Path path = temp.resolve("original.bin");
        var backup = new HallBackup(UUID.randomUUID(), Map.of(
                new Pos(-200, 80, 23), "minecraft:quartz_stairs[facing=north]", new Pos(130, 83, 87), "minecraft:air"));
        backup.save(path);
        assertThrows(IOException.class, () -> backup.save(path));
        assertEquals(backup, HallBackup.load(path));
        Files.write(path, new byte[3]);
        assertThrows(IOException.class, () -> HallBackup.load(path));
    }

    @Test
    void hallStationsHaveModelsAndLeaveAccessClear() throws Exception {
        var plan = new HallPlan(new Pos(129, 80, 80));
        var zones = new YamlConfiguration();
        zones.load(Path.of("src/main/resources/zones.yml").toFile());
        var yaml = new YamlConfiguration();
        yaml.load(Path.of("src/main/resources/hypeplay.yml").toFile());
        var stations = yaml.getConfigurationSection("stations");
        var games = java.util.EnumSet.noneOf(Game.class);
        for (String id : stations.getKeys(false)) {
            var s = stations.getConfigurationSection(id);
            var anchor = zones.getConfigurationSection("anchors." + s.getString("anchor"));
            Pos p = new Pos((int) anchor.getDouble("x") + s.getInt("x"), anchor.getInt("y"),
                    (int) anchor.getDouble("z") + s.getInt("z"));
            String game = s.getString("game");
            games.add(Game.valueOf(game.toUpperCase(java.util.Locale.ROOT)));
            assertFalse(plan.blocks().containsKey(p), id);
            plan.station(p, game);
            if (!game.equals("board")) assertTrue(Files.isRegularFile(Path.of(
                    "../../../models/festival/hp_" + s.getString("model") + ".bbmodel")), id);
        }
        assertEquals(java.util.EnumSet.allOf(Game.class), games);
        var blocks = plan.blocks();
        assertEquals("air", blocks.get(new Pos(129, 81, 56)));
        assertEquals("air", blocks.get(new Pos(116, 80, 68)));
        assertEquals("air", blocks.get(new Pos(121, 83, 87)));
        assertEquals("quartz_stairs[facing=south]", blocks.get(new Pos(121, 83, 90)));
        assertFalse(blocks.containsKey(new Pos(121, 84, 91)));
    }

    @Test
    void accuracyAndPointBounds() {
        assertEquals(0, Round.shot(0, false));
        assertEquals(3, Round.shot(0, true));
        assertEquals(2, Round.shot(1, true));
        assertEquals(0, Round.shot(2, true));
        assertEquals(100, Round.prize(0));
        assertEquals(30, Round.prize(1));
        assertEquals(0, Round.prize(2));
        assertEquals(30, Round.points(140, 30));
        assertEquals(0, Round.points(0, 30));
        assertEquals(1, Round.points(1, 30));
        var game = new Round(Game.SPRINT, 500);
        game.click(50, true, true);
        game.click(60, true, true);
        game.click(8000, true, true);
        assertEquals(2, game.score);
    }

    @Test
    void reactionPenalizesEarlyClicksAndDanceScoresOncePerCue() {
        var reaction = new Round(Game.REACTION, 500);
        reaction.click(100, true, true);
        assertTrue(reaction.done(100));
        assertEquals(0, reaction.score);
        var dance = new Round(Game.DANCE, 500);
        boolean left = dance.cue(500).contains("←");
        dance.click(500, left, true);
        dance.click(600, left, true);
        assertEquals(12, dance.score);
        assertTrue(dance.done(9500));
    }

    @Test
    void leaderboardCooldownAndLocalMidnightSurviveRestart() throws Exception {
        var file = temp.resolve("test.yml").toFile();
        var zone = ZoneId.of("Europe/Bucharest");
        Instant t = Instant.parse("2026-12-11T21:59:30Z");
        UUID id = UUID.randomUUID();
        var records = new Tournament(file, zone, 1, 60);
        assertTrue(records.eligible(t, Game.HOOP, id));
        records.record(t, Game.HOOP, id, "Guest", 8, true);
        records.record(t, Game.HOOP, id, "Guest", 3, false);
        var saved = new Tournament(file, zone, 1, 60);
        assertFalse(saved.eligible(t.plusSeconds(40), Game.HOOP, id));
        assertTrue(saved.eligible(t, Game.CLAW, id));
        assertEquals("Guest 8", saved.top(t, Game.HOOP, 3));
        assertEquals("-", saved.top(t.plusSeconds(60), Game.HOOP, 3));
        assertTrue(saved.eligible(t.plusSeconds(60), Game.HOOP, id));
        saved.record(t.plusSeconds(60), Game.HOOP, id, "Guest", 10, true);
        assertFalse(saved.eligible(t.plusSeconds(600), Game.HOOP, id));
    }
}
