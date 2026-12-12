package ro.nibiru.events.stage;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.events.api.fixture.Fixture;
import ro.nibiru.events.api.zone.ZoneService;
import ro.nibiru.events.fixture.SimpleFixtureService;
import ro.nibiru.events.fixture.model.FixtureModels;

class StageTest {
    @TempDir Path temp;

    @Test
    void snapshotPreservesWorldBoundsAirAndBlockProperties() throws IOException {
        var box = new StageBox(-2, 80, 127, 0, 81, 127);
        var saved = new StageBackup(UUID.randomUUID(), box,
                List.of("minecraft:air", "minecraft:iron_bars[east=true,north=false,south=true,waterlogged=false,west=false]"),
                new int[]{0, 1, 0, 0, 1, 1});
        Path file = temp.resolve("data/stage-backup.dat");
        saved.write(file);
        var copy = StageBackup.read(file);
        assertEquals(saved.world(), copy.world());
        assertEquals(box, copy.box());
        assertEquals(saved.palette(), copy.palette());
        assertArrayEquals(saved.indices(), copy.indices());
        byte[] bytes = Files.readAllBytes(file);
        bytes[bytes.length - 8] ^= 1;
        Files.write(file, bytes);
        assertThrows(IOException.class, () -> StageBackup.read(file));
    }

    private YamlConfiguration defaults() throws Exception {
        var yaml = new YamlConfiguration();
        try (var reader = new InputStreamReader(getClass().getResourceAsStream("/stage.yml"), StandardCharsets.UTF_8)) {
            yaml.load(reader);
        }
        return yaml;
    }

    @Test
    void arenaEnvelopeIncludesFrontFacetsButExcludesFloorBarriersAndYard() throws Exception {
        var yaml = defaults();
        assertTrue(yaml.isBoolean("stage.built"));
        assertFalse(yaml.getBoolean("stage.built"));
        StagePlan plan = StagePlan.parse(yaml);
        assertEquals("world", plan.world());
        StageBox box = plan.clear();
        assertEquals(new StageBox(-17 - 48, 80, 128 - 2, -17 + 48, 80 + 28, 128 + 24), box);
        assertEquals(97 * 29 * 27, box.size());
        var visited = new HashSet<Integer>();
        for (int i = 0; i < box.size(); i++) {
            int x = box.x(i), y = box.y(i), z = box.z(i);
            assertTrue(box.contains(new StageBox(x, y, z, x, y, z)));
            assertTrue(visited.add(((z - 126) * 29 + y - 80) * 97 + x + 65));
        }
        assertTrue(plan.floor().stream().allMatch(fill -> box.contains(fill.box())));
        assertEquals(7, plan.pieces().stream().map(StagePlan.Piece::model).distinct().count());
        var deck = plan.pieces().stream().filter(p -> p.id().equals("deck")).findFirst().orElseThrow();
        assertEquals("stage_front", deck.anchor());
        var at = SimpleFixtureService.offset(new Location(null, -16.5, 85, 128.5, 180, 0), deck.offset());
        assertEquals(-17, at.getX(), .02);
        assertEquals(127, at.getZ() - 10 + 1.0 / 16, .02);
        assertEquals(85, at.getY() + 2, .02);
    }

    @Test
    void fixturesAppearBeforeActionsAndAreReplacedOnReload() throws Exception {
        var loader = getClass().getClassLoader();
        Plugin plugin = (Plugin) Proxy.newProxyInstance(loader, new Class<?>[]{Plugin.class},
                (proxy, method, args) -> Logger.getAnonymousLogger());
        ZoneService zones = (ZoneService) Proxy.newProxyInstance(loader, new Class<?>[]{ZoneService.class},
                (proxy, method, args) -> args[0].equals("missing") ? Optional.empty()
                        : Optional.of(new Location(null, -16.5, 85, 128.5, 180, 0)));
        var ids = new HashSet<String>();
        var models = new FixtureModels() {
            public void place(Fixture fixture, Location at) {
                assertTrue(ids.add(fixture.id()));
                assertTrue(fixture.modelId().orElseThrow().startsWith("fx_"));
            }
            public void animate(Fixture fixture, Location at, String action) {}
            public void remove(String id) { ids.remove(id); }
            public void closeAll() { ids.clear(); }
            public String describe() { return ""; }
        };
        Path file = temp.resolve("fixtures.yml");
        try (var stream = getClass().getResourceAsStream("/fixtures.yml")) {
            Files.copy(stream, file);
        }
        var service = new SimpleFixtureService(plugin, zones, models);
        service.load(file.toFile());
        assertEquals(30, ids.size());
        Files.writeString(file, """
                fixtures:
                  no-body: {type: laser, anchor: stage_front}
                  no-anchor: {type: laser, anchor: missing, model: fx_laser_head}
                  remaining: {type: laser, anchor: stage_front, model: fx_laser_head}
                """);
        service.load(file.toFile());
        assertEquals(java.util.Set.of("remaining"), ids);
        service.shutdown();
        assertTrue(ids.isEmpty());
        var standalone = new SimpleFixtureService(plugin, zones, FixtureModels.none());
        standalone.load(file.toFile());
        assertEquals(3, standalone.all().size());
    }

    @Test
    void invalidBoundsAndOutOfBackupFillsAreRejected() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> new StageBox(0, 0, 0, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new StageBox(0, 0, 0, 1000, 1000, 1000));
        var yaml = defaults();
        yaml.set("clear.min", List.of(-65, 81, 126));
        assertThrows(IllegalArgumentException.class, () -> StagePlan.parse(yaml));
    }
}
