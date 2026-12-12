package ro.nibiru.events.stage;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SiteTitleTest {

    @Test
    void findsTheGeneratorsTitleByPositionAndText() {
        assertTrue(SiteTitle.matches(-16.5, 114, 121.5, "PLAJ\u00c4\u201a, TE ROG!"));
        // NibiruCore writes it with diacritics (Arena.java); the plain spelling matches too.
        assertTrue(SiteTitle.matches(-16.5, 114, 121.5, "PLAJĂ, TE ROG!"));
        assertTrue(SiteTitle.matches(-16.5, 114, 121.5, " Plaja, te rog! "));
        assertFalse(SiteTitle.matches(-16.5, 114, 121.5, "VIP"));
        assertFalse(SiteTitle.matches(-16.5, 110, 121.5, "PLAJA, TE ROG!"));
        assertFalse(SiteTitle.matches(0, 114, 121.5, "PLAJA, TE ROG!"));
    }

    @Test
    void restoreWithoutABackupDoesNothing(@TempDir Path dir) throws IOException {
        // The title was already removed by hand on the live server: nothing saved, nothing to put back.
        // No world is touched, so a null world is fine here.
        new SiteTitle(dir.resolve("data/site-title.txt")).sync(null, false);
        assertFalse(Files.exists(dir.resolve("data/site-title.txt")));
    }

    @Test
    void backupRoundTripsAndChecksTheWorld(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("data/site-title.txt");
        UUID world = UUID.randomUUID();
        String snbt = "{text:'{\"text\":\"PLAJĂ,\nTE ROG!\"}',Tags:[\"nibiru_prop\"]}";
        new SiteTitle.Backup(world, 180f, 0f, snbt).save(file);
        assertEquals(4, Files.readAllLines(file).size(), "one line per field");
        var read = SiteTitle.Backup.read(file, world);
        assertEquals(snbt, read.snapshot());
        assertEquals(180f, read.yaw());
        assertThrows(IOException.class, () -> SiteTitle.Backup.read(file, UUID.randomUUID()));
        Files.writeString(file, "garbage");
        assertThrows(IOException.class, () -> SiteTitle.Backup.read(file, world));
    }

    @Test
    void stageConfigHasTheSwitch() throws IOException {
        String stage = Files.readString(Path.of("src/main/resources/stage.yml"));
        assertTrue(stage.contains("hide-site-title: true"));
    }
}
