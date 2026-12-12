package ro.nibiru.events.stage;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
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
    void footprintCoversDeckAndPlazaOnce() throws Exception {
        var yaml = defaults();
        assertTrue(yaml.isBoolean("stage.built"));
        assertFalse(yaml.getBoolean("stage.built"));
        StagePlan plan = StagePlan.parse(yaml);
        assertEquals("world", plan.world());
        assertEquals(new StageBox(-91, 80, 126, 57, 123, 152), plan.clear());
        record Point(int x, int y, int z) {}
        var visited = new HashSet<Point>();
        for (StageBox box : plan.footprint()) {
            for (int i = 0; i < box.size(); i++) {
                int x = box.x(i), y = box.y(i), z = box.z(i);
                assertTrue(box.contains(x, y, z));
                assertTrue(visited.add(new Point(x, y, z)));
            }
        }
        assertEquals(202483, visited.size());
        assertTrue(AccessZones.inside(plan.footprint(), 49, 90, 123)); // east palm crown
        assertTrue(AccessZones.inside(plan.footprint(), -83, 89, 155)); // overhanging rear leaves
        // The site generator's plaza PA (MainStage.delayTower, barrierRun with site = true): every block
        // of the four delay towers, their Y 79 pads and every funnel bar is saved and cleared.
        for (int x : new int[]{18, -18, 53, -53}) {
            int cx = -17 - x, cz = 128 - 46;
            for (int dx = -3; dx <= 3; dx++)
                for (int dz = -3; dz <= 3; dz++)
                    for (int y = 79; y <= 94; y++)
                        assertTrue(AccessZones.inside(plan.footprint(), cx + dx, y, cz + dz), cx + dx + " " + y + " " + (cz + dz));
        }
        for (int side : new int[]{-1, 1}) {
            for (int[] run : new int[][]{{48, 3, 23, 46}, {23, 46, 60, 62}, {8, 13, 8, 24}}) {
                int x1 = side * run[0], d1 = run[1], x2 = side * run[2], d2 = run[3];
                int steps = Math.max(Math.abs(x2 - x1), Math.abs(d2 - d1));
                for (int i = 0; i <= steps; i++) {
                    if (i % 15 >= 13) continue; // the generator's access breaks
                    double t = (double) i / steps;
                    int x = -17 - (int) Math.round(x1 + (x2 - x1) * t), z = 128 - (int) Math.round(d1 + (d2 - d1) * t);
                    assertTrue(AccessZones.inside(plan.footprint(), x, 80, z), x + " 80 " + z);
                }
            }
        }
        for (var fill : plan.floor()) {
            var box = fill.box();
            for (int i = 0; i < box.size(); i++) {
                assertTrue(AccessZones.inside(plan.footprint(), box.x(i), box.y(i), box.z(i)));
            }
        }
        assertEquals(26312, plan.floor().stream().mapToInt(f -> f.box().size()).sum());
        assertEquals(78, plan.pieces().size());
        assertEquals(23, plan.pieces().stream().map(StagePlan.Piece::model).distinct().count());
        // Delay towers stand mirrored about the stage centre line, each with its hang and subs.
        var delays = plan.pieces().stream().filter(p -> p.id().startsWith("delay") && !p.id().equals("delay")).toList();
        assertEquals(12, delays.size());
        for (var piece : delays) {
            assertEquals("stage_front", piece.anchor());
            assertTrue(delays.stream().anyMatch(p -> p.model().equals(piece.model())
                    && p.offset()[0] == -piece.offset()[0] && p.offset()[2] == piece.offset()[2]));
        }
        assertEquals(2, plan.gates().size());
        assertEquals(2, plan.edges().size());
        var anchors = resource("zones.yml");
        for (var piece : plan.pieces()) assertTrue(anchors.contains("anchors." + piece.anchor()));
        var screens = resource("screens.yml");
        for (String id : List.of("imag-west", "imag-east")) {
            var screen = screens.getConfigurationSection("screens." + id);
            assertTrue(anchors.contains("anchors." + screen.getString("anchor")));
            assertEquals(45, screen.getInt("width") * screen.getInt("height"));
            assertEquals(1, screen.getInt("fps"));
            assertEquals(List.of("now-playing", "next-stage", "clock"),
                    screen.getMapList("playlist").stream().map(row -> row.get("type")).toList());
        }
    }

    private YamlConfiguration resource(String name) throws Exception {
        var yaml = new YamlConfiguration();
        try (var reader = new InputStreamReader(getClass().getResourceAsStream("/" + name), StandardCharsets.UTF_8)) {
            yaml.load(reader);
        }
        return yaml;
    }

    @Test
    void wingModelsHaveTexturedFacesAndSeparatedBoxes() throws Exception {
        var wings = StagePlan.parse(defaults()).pieces().stream()
                .filter(p -> p.id().startsWith("wing-")).toList();
        assertEquals(10, wings.size());
        for (var piece : wings) {
            assertEquals("stage_front", piece.anchor());
            assertEquals(-18, piece.offset()[2]);
            assertTrue(wings.stream().anyMatch(other -> other.model().equals(piece.model())
                    && other.offset()[0] == -piece.offset()[0]));
        }
        for (String name : wings.stream().map(StagePlan.Piece::model).distinct().toList()) {
            var file = Path.of("../../../models/stage2", name + ".bbmodel");
            var model = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            assertEquals("idle", model.getAsJsonArray("animations").get(0).getAsJsonObject().get("name").getAsString());
            var cubes = model.getAsJsonArray("elements");
            assertFalse(cubes.isEmpty());
            for (int i = 0; i < cubes.size(); i++) {
                var cube = cubes.get(i).getAsJsonObject();
                var faces = cube.getAsJsonObject("faces");
                assertEquals(6, faces.size());
                for (var face : faces.entrySet())
                    assertEquals(0, face.getValue().getAsJsonObject().get("texture").getAsInt(), name);
                for (int j = 0; j < i; j++) {
                    var other = cubes.get(j).getAsJsonObject();
                    boolean gap = false;
                    for (int axis = 0; axis < 3; axis++) {
                        gap |= cube.getAsJsonArray("from").get(axis).getAsDouble()
                                > other.getAsJsonArray("to").get(axis).getAsDouble()
                            || other.getAsJsonArray("from").get(axis).getAsDouble()
                                > cube.getAsJsonArray("to").get(axis).getAsDouble();
                    }
                    assertTrue(gap, name + " boxes " + i + " and " + j);
                }
            }
        }
    }

    @Test
    void routeHasOpenLandingsStairsPitClearanceAndAContinuousRunway() throws Exception {
        var plan = StagePlan.parse(defaults());
        record Point(int x, int y, int z) {}
        var blocks = new HashMap<Point, String>();
        for (var fill : plan.floor()) {
            var b = fill.box();
            for (int i = 0; i < b.size(); i++)
                blocks.put(new Point(b.x(i), b.y(i), b.z(i)), fill.block());
        }
        assertEquals(25922, blocks.size());
        var route = new ArrayList<Point>();
        for (int z=87;z<=120;z++) {
            for (int x=-29;x<=-27;x++)
                assertEquals("minecraft:black_concrete",blocks.get(new Point(x,z>=99 && z<=101 ? 83 : 82,z)));
            for (int x : new int[]{-30,-26}) for (int y=80;y<=81;y++) {
                if (x==-26 && z>=99 && z<=101) continue;
                assertTrue(List.of("minecraft:black_concrete","minecraft:sea_lantern").contains(blocks.get(new Point(x,y,z))));
            }
        }
        for (int z=99;z<=101;z++) for (int i=0;i<5;i++) {
            int x=-26+i;
            assertTrue(blocks.get(new Point(x,80+i,z)).contains("stairs[facing=east]"));
            assertTrue(AccessZones.inside(plan.restricted(),x,81+i,z));
            // The player still overlaps this step when climbing the next half block.
            if (i < 4) assertNull(blocks.get(new Point(x,83+i,z)));
            assertNotNull(blocks.get(new Point(x,Math.min(87,84+i),z)));
            route.add(new Point(x,81+i,z));
        }
        for (int side : new int[]{-1,1}) {
            for (int d=22;d<=74;d++) {
                int x=-17+side*d;
                for (int z=148;z<=150;z++) route.add(new Point(x,85,z));
                if (d>=24) for (int y=85;y<=89;y++)
                    assertEquals("minecraft:black_concrete",blocks.get(new Point(x,y,143)));
            }
            for (int z=142;z<=149;z++) route.add(new Point(-17+side*22,85,z));
            for (int d=0;d<=22;d++) route.add(new Point(-17+side*d,85,142));
        }
        for (int z=138;z<=142;z++) route.add(new Point(-17,85,z));
        for (int i = 0; i < 3; i++) {
            for (int x = -25; x <= -23; x++) {
                if (i > 0) assertNull(blocks.get(new Point(x, 85 - i, 83 + i)));
                assertNotNull(blocks.get(new Point(x, Math.min(85, 86 - i), 83 + i)));
            }
            route.add(new Point(-17, 81 + i, 71 + i));
            route.add(new Point(-24, 83 - i, 83 + i));
        }
        for (int z = 74; z <= 82; z++) route.add(new Point(z <= 78 ? -17 : -24, 83, z));
        for (int x = -24; x <= -17; x++) route.add(new Point(x, 83, 78));
        for (int x = -28; x <= -24; x++) route.add(new Point(x, 80, 86));
        for (var gate : plan.gates()) {
            for (int x = gate.x0(); x <= gate.x1(); x++)
                assertTrue(blocks.remove(new Point(x, 80, gate.z0())).startsWith("minecraft:iron_bars"));
        }
        for (int z = 87; z <= 121; z++)
            for (int x = -29; x <= -27; x++) route.add(new Point(x, 80, z));
        for (int x = -90; x < 57; x++) route.add(new Point(x, 80, 121));
        for (int i = 0; i < 5; i++) route.add(new Point(-30, 81 + i, 122 + i));
        for (int x = -30; x <= -17; x++) route.add(new Point(x, 85, 127));
        for (int z = 97; z <= 126; z++)
            for (int x = -19; x <= -15; x++) route.add(new Point(x, 85, z));
        for (var step : route) {
            if (step.y() > 80) {
                var support = blocks.get(new Point(step.x(), step.y() - 1, step.z()));
                assertNotNull(support, step.toString());
                assertNotEquals("minecraft:air", support);
            }
            for (int dy = 0; dy < 2; dy++) {
                var headroom = new Point(step.x(), step.y() + dy, step.z());
                assertEquals("minecraft:air", blocks.getOrDefault(headroom, "minecraft:air"), headroom.toString());
            }
        }
    }

    @Test
    void rebuildRestoresEveryOldPartBeforeSamplingAndClearsOnlyAfterLastSnapshot() throws Exception {
        var plan = StagePlan.parse(defaults());
        var old = new StageBackup(UUID.randomUUID(), new StageBox(-65, 80, 126, 31, 108, 152),
                List.of("minecraft:air"), new int[75951]);
        assertEquals(old.indices().length, old.box().size());
        var steps = plan.rebuild(List.of(old, old));
        assertEquals(old.box(), steps.getFirst().box());
        var phases = steps.stream().map(StagePlan.Work::phase).toList();
        assertEquals(2, phases.indexOf(StagePlan.Phase.SNAPSHOT));
        assertEquals(1, phases.lastIndexOf(StagePlan.Phase.RESTORE));
        int size = plan.footprint().size();
        assertEquals(2 + size, phases.indexOf(StagePlan.Phase.CLEAR));
        assertEquals(1 + size, phases.lastIndexOf(StagePlan.Phase.SNAPSHOT));
        assertEquals(2 + 2 * size, phases.indexOf(StagePlan.Phase.FILL));
        assertEquals(1 + 2 * size, phases.lastIndexOf(StagePlan.Phase.CLEAR));
    }

    @Test
    void migrationAndRebuildPreserveTheFirstWorldAcrossChangedFootprints() throws Exception {
        var store = new StageSnapshots(temp.resolve("stage-backup.dat"));
        var id = UUID.randomUUID();
        var palette = List.of("minecraft:air", "minecraft:stone", "minecraft:iron_bars");
        var original = new int[]{1, 0, 1, 2, 0, 1, 2, 0};
        var world = original.clone();
        var legacy = new StageBox(0, 80, 0, 2, 80, 0);
        new StageBackup(id, legacy, palette, new int[]{1, 0, 1}).write(temp.resolve("stage-backup.dat"));
        java.util.Arrays.fill(world, 0, 3, 2);
        for (int start : List.of(0, 2)) {
            var deck = new StageBox(start, 80, 0, 4, 80, 0);
            var lane = new StageBox(3, 80, 0, 7, 80, 0);
            var union = StageSnapshots.union(List.of(deck, lane));
            var plan = new StagePlan("world", deck, List.of(new StagePlan.Fill(deck, "minecraft:iron_bars")),
                    List.of(), union, List.of(), List.of(), List.of());
            var saved = store.read();
            var dir = store.begin();
            for (var work : plan.rebuild(saved)) {
                var box = work.box();
                switch (work.phase()) {
                    case RESTORE -> System.arraycopy(saved.get(work.index()).indices(), 0, world, box.x0(), box.size());
                    case SNAPSHOT -> {
                        assertArrayEquals(original, world);
                        var data = java.util.Arrays.copyOfRange(world, box.x0(), box.x1() + 1);
                        new StageBackup(id, box, palette, data).write(dir.resolve(work.index() + ".dat"));
                        if (work.index() == union.size() - 1) store.publish(dir, union.size());
                    }
                    case CLEAR -> java.util.Arrays.fill(world, box.x0(), box.x1() + 1, 0);
                    case FILL -> java.util.Arrays.fill(world, box.x0(), box.x1() + 1, 2);
                }
            }
        }
        for (var part : store.read()) System.arraycopy(part.indices(), 0, world, part.box().x0(), part.box().size());
        assertArrayEquals(original, world);
    }

    @Test
    void restrictedFacesAndOverlappingExits() throws Exception {
        var zones = StagePlan.parse(defaults()).restricted();
        assertTrue(AccessZones.inside(zones, -30, 80, 87));
        assertTrue(AccessZones.inside(zones, -26, 86, 120));
        assertFalse(AccessZones.inside(zones, -31, 80, 87));
        assertFalse(AccessZones.inside(zones, -28, 79, 87));
        assertFalse(AccessZones.inside(zones, -28, 87, 87));
        assertTrue(AccessZones.inside(zones, -17, 85, 100));
        assertTrue(AccessZones.inside(zones, -15, 85, 115));
        for (var exit : AccessZones.exits(zones, -17, 85, 121))
            assertFalse(AccessZones.inside(zones, exit.x(), 85, exit.z()));
        assertEquals(new AccessZones.Exit(-20, 119), AccessZones.exits(zones, -17, 85, 121).getFirst());
        assertEquals(new AccessZones.Exit(-31, 96), AccessZones.exits(zones, -30, 80, 96).getFirst());
    }

    @Test
    void chaseUsesMusicStartOffsetSubdivisionsAndLoopClock() {
        var grid = new ro.nibiru.events.api.music.BeatGrid(128, 125, 4, java.util.Map.of());
        assertEquals(-1, RunwayChase.phase(1124, 1000, grid, 60000));
        assertEquals(0, RunwayChase.phase(1125, 1000, grid, 60000));
        assertEquals(1, RunwayChase.phase(1243, 1000, grid, 60000));
        assertEquals(4, RunwayChase.phase(1594, 1000, grid, 60000));
        assertEquals(0, RunwayChase.phase(48000, 1000, grid, 60000));
        assertEquals(-1, RunwayChase.phase(61000, 1000, grid, 60000));
        assertEquals(-1, RunwayChase.phase(0, 1000, grid, 60000));
    }

    @Test
    void oldSnapshotStaysActiveUntilWholeUnionIsReadyAndSurvivesRetirement() throws Exception {
        var legacy = temp.resolve("stage-backup.dat");
        var store = new StageSnapshots(legacy);
        var world = UUID.randomUUID();
        var box = new StageBox(0, 80, 0, 1, 80, 0);
        new StageBackup(world, box, List.of("minecraft:stone"), new int[2]).write(legacy);
        var original = Files.readAllBytes(legacy);
        var parts = StageSnapshots.union(List.of(box, new StageBox(1, 80, 0, 2, 80, 0), box));
        assertEquals(List.of(box, new StageBox(2, 80, 0, 2, 80, 0)), parts);
        assertFalse(store.matches(world, parts));
        var dir = store.begin();
        for (int n = 0; n < parts.size(); n++) {
            var part = parts.get(n);
            new StageBackup(world, part, List.of("minecraft:stone"), new int[part.size()]).write(dir.resolve(n + ".dat"));
            assertEquals(1, store.read().size());
        }
        store.publish(dir, 2);
        assertTrue(store.matches(world, parts));
        assertFalse(store.matches(UUID.randomUUID(), parts));
        assertEquals(parts, store.read().stream().map(StageBackup::box).toList());
        Files.writeString(dir.resolve("1.dat"), "truncated");
        assertThrows(IOException.class, store::read);
        store.retire();
        assertFalse(store.available());
        assertArrayEquals(original, Files.readAllBytes(legacy));
        Files.delete(temp.resolve("stage-active"));
        assertThrows(IOException.class, store::read);
    }

    @Test
    void upgradeKeepsLiveEditsAndMarksLayoutPendingUntilBuild() throws Exception {
        Files.writeString(temp.resolve("stage.yml"), "stage: {built: true}\n");
        Files.writeString(temp.resolve("zones.yml"), "anchors: {screen_arena: {x: 999}}\n");
        Files.writeString(temp.resolve("fixtures.yml"), "arrays: {heads: {count: 3}}\n");
        Files.writeString(temp.resolve("screens.yml"), "screens: {}\n");
        Files.writeString(temp.resolve("tracks.yml"), "tracks: {demo-128: {bpm: 120}}\n");
        StageUpgrade.install(temp);
        var yaml = YamlConfiguration.loadConfiguration(temp.resolve("stage.yml").toFile());
        assertTrue(yaml.getBoolean("stage.built") && yaml.getBoolean("stage.pending"));
        assertEquals(78, StagePlan.parse(yaml).pieces().size());
        var zones = YamlConfiguration.loadConfiguration(temp.resolve("zones.yml").toFile());
        assertEquals(999, zones.getInt("anchors.screen_arena.x"));
        assertTrue(zones.contains("anchors.runway"));
        var fixtures = YamlConfiguration.loadConfiguration(temp.resolve("fixtures.yml").toFile());
        assertEquals(3, fixtures.getInt("arrays.heads.count"));
        assertTrue(fixtures.contains("arrays.roof-heads"));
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
        // Counts include the 4 silent disco heads (anchor silent_disco, always placed).
        assertEquals(34, ids.size());
        assertFalse(ids.contains("runway-fire-1"));
        service.stageBuilt(true);
        service.stageBuilt(true);
        assertEquals(68, ids.size());
        assertTrue(ids.contains("runway-fire-1"));
        service.stageBuilt(false);
        assertEquals(34, ids.size());
        assertTrue(ids.contains("heads-1"));
        service.stageBuilt(true);
        assertEquals(142, service.all().size());
        service.centralBuilt(true);
        assertEquals(74, ids.size());
        assertEquals(6, service.resolve("central-rig").size());
        service.centralBuilt(false);
        assertEquals(68, ids.size());
        assertTrue(service.groups().containsAll(List.of("top", "bottom", "towers", "runway", "pit", "foh")));
        var anchors = resource("zones.yml");
        for (var f : service.all()) assertTrue(anchors.contains("anchors." + f.anchor()));
        for (var cue : resource("shows/main-stage-demo.yml").getMapList("cues")) {
            if ("fixture".equals(cue.get("type"))) assertFalse(service.resolve(cue.get("target").toString()).isEmpty());
        }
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
