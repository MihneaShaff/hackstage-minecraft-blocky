package ro.nibiru.events.show;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.nibiru.events.api.music.BeatGrid;
import ro.nibiru.events.api.music.Track;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.Show;
import ro.nibiru.events.music.SimpleMusicServiceAccess;

class ShowLoaderTest {

    @TempDir
    Path tmp;

    @Test
    void repeatExpandsIntoSeparateCues() throws IOException {
        Path file = tmp.resolve("test.yml");
        Files.writeString(file, """
                id: test
                duration: 10s
                cues:
                  - at: 2
                    type: fx
                    effect: nibiru:flame_jet
                    anchor: pyro_left
                    repeat: 3
                    every: 1.5s
                  - at: 1
                    type: title
                    title: "hello"
                """);
        Show show = ShowLoader.load(file.toFile());

        assertEquals("test", show.id());
        assertEquals(200, show.durationTicks());
        List<Integer> ticks = show.cues().stream().map(Cue::atTick).toList();
        assertEquals(List.of(20, 40, 70, 100), ticks, "cue-urile sunt sortate si 'repeat' e expandat");

        Cue fx = show.cues().get(1);
        assertEquals("fx", fx.type());
        assertEquals("nibiru:flame_jet", fx.requireString("effect"));
        assertFalse(fx.params().containsKey("repeat"), "parametrii rezervati nu ajung la handler");
    }

    @Test
    void durationExtendsToLastCue() throws IOException {
        Path file = tmp.resolve("short.yml");
        Files.writeString(file, """
                id: short
                duration: 1s
                cues:
                  - at: 5
                    type: message
                    text: "late"
                """);
        assertTrue(ShowLoader.load(file.toFile()).durationTicks() > 100);
    }

    @Test
    void bundledDemoShowsLoad() throws URISyntaxException {
        Map<String, Track> tracks = bundledTracks();
        for (String name : List.of("artist-reveal-demo.yml", "concert-demo.yml", "pyro-demo.yml", "mega-demo.yml", "central-stage-demo.yml")) {
            File file = new File(Objects.requireNonNull(getClass().getResource("/shows/" + name)).toURI());
            Show show = ShowLoader.load(file, id -> Optional.ofNullable(tracks.get(id)));
            assertFalse(show.cues().isEmpty(), name + " are cue-uri");
            assertTrue(show.durationTicks() >= show.cues().getLast().atTick(), name + ": durata acopera ultimul cue");
        }
    }

    @Test
    void megaDemoMatchesTheRigAndKeepsThePatternOnTheGrid() throws Exception {
        var loader = getClass().getClassLoader();
        var plugin = (org.bukkit.plugin.Plugin) java.lang.reflect.Proxy.newProxyInstance(loader,
                new Class[]{org.bukkit.plugin.Plugin.class}, (p, m, args) -> java.util.logging.Logger.getAnonymousLogger());
        var anchors = YamlConfiguration.loadConfiguration(new File(
                Objects.requireNonNull(getClass().getResource("/zones.yml")).toURI())).getConfigurationSection("anchors");
        var zones = (ro.nibiru.events.api.zone.ZoneService) java.lang.reflect.Proxy.newProxyInstance(loader,
                new Class[]{ro.nibiru.events.api.zone.ZoneService.class}, (p, m, args) -> {
                    assertTrue(Objects.requireNonNull(anchors).contains(args[0].toString()), args[0].toString());
                    return Optional.of(new org.bukkit.Location(null, 0, 0, 0));
                });
        var rig = new ro.nibiru.events.fixture.SimpleFixtureService(plugin, zones,
                ro.nibiru.events.fixture.model.FixtureModels.none());
        rig.registerBuiltinDrivers(false);
        File config = new File(Objects.requireNonNull(getClass().getResource("/fixtures.yml")).toURI());
        rig.load(config);
        var tracks = bundledTracks();
        var show = ShowLoader.load(new File(Objects.requireNonNull(getClass().getResource("/shows/mega-demo.yml")).toURI()),
                id -> Optional.ofNullable(tracks.get(id)));
        assertEquals(1220, show.durationTicks());
        var chase = show.cues().stream().filter(c -> "ignition".equals(c.params().get("name"))).toList();
        assertEquals(16, chase.size());
        for (int i = 0; i < chase.size(); i++) {
            var cue = chase.get(i);
            assertEquals(Math.round((16000 + i * 468.75) / 50), cue.atTick());
            assertEquals(i, cue.number("_step", -1));
        }
        var rows = new ArrayList<Cue>();
        var section = YamlConfiguration.loadConfiguration(config).getConfigurationSection("presets");
        for (Cue cue : show.cues()) {
            if (cue.type().equals("fixture")) rows.add(cue);
            if (cue.type().equals("preset")) {
                String name = cue.requireString("name");
                assertTrue(rig.presets().names().contains(name), name);
                for (var raw : Objects.requireNonNull(section).getMapList(name)) {
                    var params = new java.util.HashMap<String, Object>();
                    raw.forEach((k, v) -> params.put(k.toString(), v));
                    rows.add(new Cue(0, "fixture", params));
                }
            }
        }
        var types = new java.util.HashSet<String>();
        for (Cue cue : rows) {
            var fixtures = rig.resolve(cue.requireString("target"));
            assertFalse(fixtures.isEmpty(), cue.toString());
            for (var fixture : fixtures) {
                assertTrue(rig.locate(fixture).isPresent());
                types.add(fixture.type().id());
                assertTrue(rig.actions(fixture.type()).contains(cue.requireString("action")), cue.toString());
            }
        }
        assertEquals(10, types.size());
    }

    @Test
    void beatPositionsFollowTheTrack() throws IOException {
        // 120 BPM: un beat = 500 ms = 10 tick-uri. Piesa porneste la 2s (40 tick-uri) in show.
        Track track = new Track("t", "t", "nibiru:music.t", new BeatGrid(120, 0, 4, Map.of("drop", 3)), 10_000);
        Path file = tmp.resolve("music.yml");
        Files.writeString(file, """
                id: music
                music:
                  track: t
                  at: 2s
                cues:
                  - beat: drop 1.1
                    type: fixture
                    target: flames
                    action: fire
                    repeat: 3
                    every-beats: 0.5
                  - beat: 2.1
                    type: fixture
                    target: fireworks
                    action: launch
                    lead: 1s
                """);
        Show show = ShowLoader.load(file.toFile(), id -> id.equals("t") ? Optional.of(track) : Optional.empty());

        assertEquals("t", show.trackId());
        Cue music = show.cues().getFirst();
        assertEquals("sound", music.type(), "piesa porneste ca un cue de sunet");
        assertEquals(40, music.atTick());

        List<Cue> flames = show.cues().stream().filter(c -> "flames".equals(c.params().get("target"))).toList();
        // drop = bara 3 = 8 beat-uri = 4s dupa startul piesei -> 6s = 120 tick-uri; apoi din jumatate in jumatate de beat.
        assertEquals(List.of(120, 125, 130), flames.stream().map(Cue::atTick).toList());
        assertEquals(List.of(0, 1, 2), flames.stream().map(c -> c.params().get("_step")).toList());
        assertEquals(500.0, flames.getFirst().number("_beat_ms", 0));

        Cue firework = show.cues().stream().filter(c -> "fireworks".equals(c.params().get("target"))).findFirst().orElseThrow();
        // bara 2 = 4 beat-uri = 2s -> 4s in show, minus lead 1s = 3s = 60 tick-uri.
        assertEquals(60, firework.atTick());
        assertEquals(1000.0, firework.number("_lead_ms", 0));
        assertTrue(show.durationTicks() >= 40 + 200, "show-ul tine cel putin cat piesa");
    }

    @Test
    void beatWithoutMusicIsAnError() throws IOException {
        Path file = tmp.resolve("nomusic.yml");
        Files.writeString(file, """
                id: nomusic
                cues:
                  - beat: 1.1
                    type: blackout
                """);
        assertThrows(IllegalArgumentException.class, () -> ShowLoader.load(file.toFile()));
    }

    @Test
    void mainStageDemoFlashesBothScreensOnBarNine() throws Exception {
        var file = new File(getClass().getResource("/shows/main-stage-demo.yml").toURI());
        var tracks = bundledTracks();
        var demo = ShowLoader.load(file, id -> Optional.ofNullable(tracks.get(id)));
        assertEquals(600, demo.durationTicks());
        assertEquals(List.of("imag-west", "imag-east"), demo.cues().stream()
                .filter(c -> c.atTick() == 300 && c.type().equals("screen"))
                .map(c -> c.requireString("screen")).toList());
    }

    private Map<String, Track> bundledTracks() throws URISyntaxException {
        File file = new File(Objects.requireNonNull(getClass().getResource("/tracks.yml")).toURI());
        var root = YamlConfiguration.loadConfiguration(file).getConfigurationSection("tracks");
        Map<String, Track> tracks = new java.util.HashMap<>();
        for (String id : Objects.requireNonNull(root).getKeys(false)) {
            tracks.put(id, SimpleMusicServiceAccess.parse(id, root.getConfigurationSection(id)));
        }
        return tracks;
    }
}
