package ro.nibiru.events.cinematic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.fixture.SimpleFixtureService;

class CinematicLoaderTest {

    private static CinematicSpec parse(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (InvalidConfigurationException e) {
            throw new IllegalStateException(e);
        }
        return CinematicLoader.parse("test", config);
    }

    private static String error(String yaml) {
        return assertThrows(IllegalArgumentException.class, () -> parse(yaml)).getMessage();
    }

    @Test
    void readsShotsKeyframesTextsAndActions() {
        CinematicSpec spec = parse("""
                id: demo
                bpm: 124
                shots:
                  - id: one
                    duration: 10s
                    easing: linear
                    chapter: "01 | Start"
                    camera:
                      - {anchor: stage_front, offset: [0, 10, 30], yaw: 180, pitch: 15}
                      - {anchor: stage_front, offset: [0, 5, 10], look-at: stage_center, look-offset: [0, 4, 0]}
                    text:
                      - {at: 1s, title: "NIBIRU", subtitle: "hello", fade-in: 0.2s, stay: 2s, fade-out: 0.4s}
                      - {at: 3s, lower: "line", for: 2s, style: bossbar, color: pink}
                    actions:
                      - {at: 0s, show: mega-demo}
                      - {at: 1s, fixture: [flames, co2], action: fire, pattern: chase, height: 9}
                      - {at: 2s, preset: ice-drop, audience: world}
                      - {at: 3s, points: 50, label: "Demo"}
                      - {at: 0s, crowd: {anchor: crowd_center, count: 10, layout: scatter, radius: 5, keep: 2}}
                      - {at: 0s, host: {anchor: stage_front, offset: [0, 0, -3], lines: ["Sus mainile!"], keep: cinematic}}
                      - {at: 4s, drop: "Faceti zgomot!"}
                      - {at: 5s, sound: minecraft:ui.toast.in, volume: 0.5}
                      - {at: 6s, time: night}
                      - {at: 7s, weather: clear}
                      - {at: 9s, show-stop: all}
                  - duration: 4
                    transition: glide
                    camera:
                      - {anchor: crowd_center, offset: [0, 50, 0], pitch: 90}
                """);
        assertEquals("demo", spec.id());
        assertEquals(124, spec.bpm());
        assertEquals(CinematicSpec.CameraMode.ENTITY, spec.camera());
        assertEquals(2, spec.smoothing());
        assertEquals(14, spec.length(), 1e-9);
        CinematicSpec.Shot one = spec.shots().getFirst();
        assertEquals("01 | Start", one.chapter());
        assertEquals(Easing.LINEAR, one.easing());
        assertEquals(0, one.keys().get(0).at(), 1e-9);
        assertEquals(10, one.keys().get(1).at(), 1e-9, "last keyframe defaults to the end of the shot");
        assertEquals("stage_center", one.keys().get(1).lookAt());
        assertArrayEquals(new double[]{0, 4, 0}, one.keys().get(1).lookOffset());

        var title = assertInstanceOf(CinematicSpec.Title.class, one.texts().get(0));
        assertEquals(0.2, title.fadeIn(), 1e-9);
        var lower = assertInstanceOf(CinematicSpec.Lower.class, one.texts().get(1));
        assertTrue(lower.bossbar());
        assertEquals("pink", lower.color());

        var fixture = assertInstanceOf(CinematicSpec.Fixture.class, one.actions().get(1));
        assertEquals(List.of("flames", "co2"), fixture.targets());
        assertEquals("chase", fixture.pattern());
        assertEquals(Map.of("height", 9), fixture.params());
        assertEquals("world", assertInstanceOf(CinematicSpec.Preset.class, one.actions().get(2)).audience());
        assertEquals(50, assertInstanceOf(CinematicSpec.Points.class, one.actions().get(3)).amount());
        var crowd = assertInstanceOf(CinematicSpec.Crowd.class, one.actions().get(4));
        assertFalse(crowd.grid());
        assertEquals(2, crowd.shots());
        assertEquals(CinematicSpec.KEEP_TO_END, assertInstanceOf(CinematicSpec.Host.class, one.actions().get(5)).shots());
        assertEquals("Faceti zgomot!", assertInstanceOf(CinematicSpec.Drop.class, one.actions().get(6)).line());
        assertEquals(13000, assertInstanceOf(CinematicSpec.Time.class, one.actions().get(8)).ticks());

        CinematicSpec.Shot two = spec.shots().get(1);
        assertEquals("shot-2", two.id());
        assertTrue(two.glide());
        assertEquals(4, two.keys().getFirst().at(), 1e-9, "glide: a single written keyframe lands at the end");
    }

    @Test
    void keyframesWithoutTimesAreSpreadEvenly() {
        double[] at = {Double.NaN, Double.NaN, 6, Double.NaN, Double.NaN};
        CinematicLoader.fillTimes(at, 10);
        assertArrayEquals(new double[]{0, 3, 6, 8, 10}, at, 1e-9);
    }

    @Test
    void orbitBecomesKeyframesOnTheCircle() {
        CinematicSpec spec = parse("""
                shots:
                  - duration: 9s
                    orbit: {anchor: stage_front, radius: 20, height: 8, from-angle: -45, to-angle: 45, look-offset: [0, 3, 0]}
                """);
        List<CinematicSpec.Key> keys = spec.shots().getFirst().keys();
        assertEquals(7, keys.size(), "one keyframe every 15 degrees");
        assertEquals(0, keys.getFirst().at(), 1e-9);
        assertEquals(9, keys.getLast().at(), 1e-9);
        CinematicSpec.Key middle = keys.get(3);
        assertArrayEquals(new double[]{0, 8, 20}, middle.offset(), 1e-9);
        assertEquals("stage_front", middle.lookAt(), "looks at its own anchor by default");
        assertEquals(-20 * Math.sin(Math.toRadians(45)), keys.getFirst().offset()[0], 1e-9);
    }

    @Test
    void errorsNameTheShotAndThePart() {
        assertEquals("test: shot 2 'stage': keyframe 2: lipseste 'anchor'", error("""
                shots:
                  - {duration: 2s, camera: [{anchor: foh}]}
                  - id: stage
                    duration: 3s
                    camera:
                      - {anchor: foh}
                      - {offset: [1, 2, 3]}
                """));
        assertTrue(error("shots: [{id: a, camera: [{anchor: foh}]}]").contains("shot 1 'a': lipseste 'duration'"));
        assertTrue(error("""
                shots:
                  - id: both
                    duration: 2s
                    camera: [{anchor: foh}]
                    orbit: {anchor: foh}
                """).contains("shot 1 'both':"));
        assertTrue(error("""
                shots:
                  - id: late
                    duration: 2s
                    camera: [{anchor: foh}]
                    actions: [{at: 5s, sound: minecraft:ui.toast.in}]
                """).contains("shot 1 'late': action 1: 'at' (5.0s) e dupa finalul shot-ului"));
        assertTrue(error("""
                shots:
                  - id: what
                    duration: 2s
                    camera: [{anchor: foh}]
                    actions: [{at: 1s, dance: true}]
                """).contains("shot 1 'what': action 1: are nevoie de exact una dintre"));
        assertTrue(error("""
                shots:
                  - id: txt
                    duration: 2s
                    camera: [{anchor: foh}]
                    text: [{at: 1s, words: hi}]
                """).contains("shot 1 'txt': text 1:"));
        assertTrue(error("""
                shots:
                  - id: g
                    duration: 2s
                    transition: glide
                    camera: [{anchor: foh, at: 0s}, {anchor: foh}]
                """).contains("shot 1 'g': keyframe 1: cu 'transition: glide'"));
        assertTrue(error("""
                shots:
                  - id: order
                    duration: 4s
                    camera: [{anchor: foh, at: 3s}, {anchor: foh, at: 1s}]
                """).contains("shot 1 'order': keyframe 2:"));
        assertTrue(error("shots: []").startsWith("test: lipseste lista 'shots'"));
        assertTrue(error("""
                shots:
                  - id: e
                    duration: 2s
                    easing: wobble
                    camera: [{anchor: foh}]
                """).contains("shot 1 'e': easing necunoscut"));
    }

    @Test
    void thePresentationDraftParsesAndUsesOnlyExistingAnchors() throws Exception {
        CinematicSpec spec = CinematicLoader.load(Path.of("src/main/resources/cinematics/presentation.yml").toFile());
        assertEquals("presentation", spec.id());
        assertTrue(spec.shots().size() >= 8 && spec.shots().size() <= 10, "8-10 shots");
        YamlConfiguration zones = YamlConfiguration.loadConfiguration(Path.of("src/main/resources/zones.yml").toFile());
        var anchors = zones.getConfigurationSection("anchors").getKeys(false);
        for (String used : spec.anchors()) {
            assertTrue(anchors.contains(used), "anchor '" + used + "' is not in zones.yml");
        }
        // Every camera position resolves (anchors as plain locations, no server needed).
        List<CinematicSession.Plan> plans = CinematicSession.resolve(spec.shots(), id -> {
            var s = zones.getConfigurationSection("anchors." + id);
            return s == null ? Optional.empty() : Optional.of(new Location(null, s.getDouble("x"), s.getDouble("y"),
                    s.getDouble("z"), (float) s.getDouble("yaw"), (float) s.getDouble("pitch")));
        });
        assertEquals(spec.shots().size(), plans.size());
        // The drop lands where the show's drop is: mega-demo starts with shot 2, its drop is at 31s.
        double showStart = spec.shots().getFirst().duration();
        double dropAt = showStart + spec.shots().get(1).duration();
        var drop = spec.shots().get(2).actions().stream().filter(a -> a instanceof CinematicSpec.Drop).findFirst().orElseThrow();
        assertEquals(31, dropAt + drop.at() - showStart, 0.01);
    }

    @Test
    void keyLineIsTheInverseOfTheAnchorOffset() {
        Location anchor = new Location(null, -16.5, 85, 128.5, 180, 0);
        Location eye = SimpleFixtureService.offset(anchor, new double[]{3, 2, 5});
        eye.setYaw(170);
        eye.setPitch(12.5f);
        assertEquals("- {anchor: stage_front, offset: [3.0, 2.0, 5.0], yaw: -10.0, pitch: 12.5}",
                CinematicService.keyLine("stage_front", anchor, eye));
    }
}
