package ro.nibiru.core.service.point;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.core.api.point.Point;
import ro.nibiru.core.service.YamlIO;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class WaypointMigrationTest {

    static final String[] ZONES = {"arena", "foodcourt", "crescent", "beergarden", "lunapark", "hypeplay", "planets",
            "sports", "centralstage", "entrance", "spacetheatre", "beach"};

    /** waypoints.yml as Bukkit's YamlConfiguration writes a Location. */
    static String oldFile() {
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (String name : ZONES) {
            sb.append(name).append(":\n")
                    .append("  location:\n")
                    .append("    ==: org.bukkit.Location\n")
                    .append("    world: world\n")
                    .append("    x: ").append(i * 10 + 0.5).append('\n')
                    .append("    y: 81.0\n")
                    .append("    z: ").append(-i * 7).append('\n')
                    .append("    pitch: 12.5\n")
                    .append("    yaw: -90.0\n")
                    .append("  by: MihneaShaff\n");
            i++;
        }
        return sb.toString();
    }

    @Test
    void convertsAllTwelveZoneWaypoints() {
        Instant now = Instant.parse("2026-12-12T12:00:00Z");
        WaypointMigration.Result r = WaypointMigration.convert(YamlIO.parse(oldFile()), now);
        assertEquals(List.of(), r.skipped());
        assertEquals(12, r.points().size());
        Point lunapark = r.points().stream().filter(p -> p.id().equals("lunapark")).findFirst().orElseThrow();
        assertEquals("world", lunapark.world());
        assertEquals(40.5, lunapark.x());
        assertEquals(81.0, lunapark.y());
        assertEquals(-28.0, lunapark.z());
        assertEquals(-90f, lunapark.yaw());
        assertEquals(12.5f, lunapark.pitch());
        assertEquals("MihneaShaff", lunapark.createdBy());
        assertEquals(now, lunapark.updatedAt());
    }

    @Test
    void skipsBrokenEntriesAndNormalisesNames() {
        String yaml = """
                Stage Left:
                  location: {world: world, x: 1, y: 2, z: 3}
                stage-left:
                  location: {world: world, x: 9, y: 9, z: 9}
                nowhere:
                  by: someone
                noworld:
                  location: {x: 1, y: 2, z: 3}
                '!!!':
                  location: {world: world, x: 1, y: 2, z: 3}
                """;
        WaypointMigration.Result r = WaypointMigration.convert(YamlIO.parse(yaml), Instant.EPOCH);
        assertEquals(List.of("stage-left"), r.points().stream().map(Point::id).toList());
        assertEquals(1.0, r.points().getFirst().x());
        assertEquals("?", r.points().getFirst().createdBy());
        assertEquals(4, r.skipped().size(), r.skipped().toString());
    }

    @Test
    void migrateWritesPointsAndRenamesOldFile(@TempDir Path dir) throws Exception {
        Path old = dir.resolve("waypoints.yml");
        Files.writeString(old, oldFile());
        PointRegistry registry = new PointRegistry(dir.resolve("points.yml"), Logger.getAnonymousLogger());
        registry.put(new Point("arena", "world", 1, 2, 3, 0, 0, "kept", Instant.EPOCH));

        WaypointMigration.Result r = WaypointMigration.migrate(old, registry);
        assertNotNull(r);
        assertFalse(Files.exists(old));
        assertTrue(Files.exists(dir.resolve("waypoints.yml.migrated")));
        assertEquals(12, registry.list().size());
        assertEquals("kept", registry.get("arena").orElseThrow().createdBy(), "existing points win");

        PointRegistry reread = new PointRegistry(dir.resolve("points.yml"), Logger.getAnonymousLogger());
        reread.load();
        assertEquals(registry.list(), reread.list());
        assertNull(WaypointMigration.migrate(old, registry), "second run is a no-op");
    }
}
