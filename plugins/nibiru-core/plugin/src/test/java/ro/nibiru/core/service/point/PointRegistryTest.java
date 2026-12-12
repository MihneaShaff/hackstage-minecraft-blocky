package ro.nibiru.core.service.point;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.core.api.point.Point;
import ro.nibiru.core.service.YamlIO;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class PointRegistryTest {

    @Test
    void crudPersistsAndSorts(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("points.yml");
        PointRegistry r = new PointRegistry(file, Logger.getAnonymousLogger());
        r.put(new Point("zeta", "world", 1, 2, 3, 4, 5, "a", Instant.parse("2026-12-12T10:00:00Z")));
        r.put(new Point("alpha", "world", 1.25, 80, -3.5, 90, -10, "b", Instant.EPOCH));
        assertEquals(List.of("alpha", "zeta"), r.list().stream().map(Point::id).toList());
        assertTrue(Files.readString(file).startsWith("# NibiruCore points"));

        PointRegistry again = new PointRegistry(file, Logger.getAnonymousLogger());
        again.load();
        assertEquals(r.list(), again.list());

        assertTrue(again.delete("zeta"));
        assertFalse(again.delete("zeta"));
        assertTrue(again.get("zeta").isEmpty());
        assertEquals(List.of("alpha"), again.withPrefix("al").stream().map(Point::id).toList());
    }

    @Test
    void decodeSkipsInvalidEntries() {
        String yaml = """
                good: {world: world, x: 1, y: 2, z: 3}
                Bad Id: {world: world, x: 1, y: 2, z: 3}
                noworld: {x: 1, y: 2, z: 3}
                nocoords: {world: world}
                """;
        List<String> errors = new ArrayList<>();
        List<Point> points = PointRegistry.decode(YamlIO.parse(yaml), errors);
        assertEquals(List.of("good"), points.stream().map(Point::id).toList());
        assertEquals(3, errors.size());
    }
}
