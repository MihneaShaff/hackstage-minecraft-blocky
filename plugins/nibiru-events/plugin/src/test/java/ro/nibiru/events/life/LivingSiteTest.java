package ro.nibiru.events.life;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ro.nibiru.events.activation.Activation;
import ro.nibiru.events.points.PointsLedger;
import ro.nibiru.events.screen.PixelFont;
import ro.nibiru.events.screen.ScreenService;
import ro.nibiru.events.screen.Slides;

/** The pure parts of the living site: points, camera paths, the screen font and slides, and the default YAML files. */
class LivingSiteTest {

    private static YamlConfiguration resource(String name) throws Exception {
        try (var in = LivingSiteTest.class.getClassLoader().getResourceAsStream(name)) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return yaml;
        }
    }

    @Test
    void pointsRespectTheDailyCapAndResetNextDay() {
        PointsLedger ledger = new PointsLedger(50);
        UUID p = UUID.randomUUID();
        LocalDate day = LocalDate.of(2026, 7, 17);
        assertEquals(30, ledger.earn(p, "a", 30, day));
        assertEquals(20, ledger.earn(p, "a", 30, day));
        assertEquals(0, ledger.earn(p, "a", 30, day));
        assertEquals(50, ledger.balance(p));
        assertEquals(30, ledger.earn(p, "a", 30, day.plusDays(1)));
        assertEquals(80, ledger.balance(p));
        assertEquals(-80, ledger.adjust(p, "a", -500, day.plusDays(1)));
        assertEquals(0, ledger.balance(p));
    }

    @Test
    void cameraPathPassesThroughKeyframesAndLooksAtTarget() {
        CameraPath path = new CameraPath(List.of(
                new CameraPath.Key(0, new double[]{0, 10, 0}, new double[]{0, 0, 10}),
                new CameraPath.Key(4, new double[]{10, 10, 0}, new double[]{0, 0, 10})));
        CameraPath.Pose start = path.at(0);
        assertEquals(0, start.x(), 1e-9);
        assertEquals(10, path.at(4).x(), 1e-9);
        assertEquals(10, path.at(99).x(), 1e-9);
        double mid = path.at(2).x();
        assertTrue(mid > 0 && mid < 10);
        // Looking towards +Z and down: yaw 0, positive pitch.
        assertEquals(0, start.yaw(), 1e-3);
        assertTrue(start.pitch() > 0);
    }

    @Test
    void pixelFontNormalizesAndWraps() {
        assertEquals("LADITA OPA!", PixelFont.normalize("Lădița OPA!"));
        assertEquals("?", PixelFont.normalize("€"));
        List<String> lines = PixelFont.wrap("Strange puncte la standuri", 10);
        assertTrue(lines.size() >= 3);
        lines.forEach(l -> assertTrue(l.length() <= 10));
    }

    @Test
    void slidesDrawWithoutFontsOrServer() {
        Slides slides = new Slides(file -> null);
        Slides.Context ctx = new Slides.Context() {
            @Override
            public Optional<String[]> brand(String brandId) {
                return Optional.of(new String[]{"Bulbuc Cola", "#e8484f"});
            }

            @Override
            public Optional<Map.Entry<String, Instant>> nextEvent() {
                return Optional.of(Map.entry("50 de Bani", Instant.parse("2026-07-17T19:30:00Z")));
            }

            @Override
            public Instant now() {
                return Instant.parse("2026-07-17T18:00:00Z");
            }

            @Override
            public ZoneId zone() {
                return ZoneId.of("Europe/Bucharest");
            }

            @Override
            public File assets() {
                return new File("does-not-exist");
            }
        };
        BufferedImage canvas = new BufferedImage(3 * 128, 2 * 128, BufferedImage.TYPE_INT_ARGB);
        for (String type : List.of("text", "brand", "clock", "next-event", "next-stage", "now-playing", "pulse", "color", "image")) {
            Slides.Slide slide = ScreenService.slide(Map.of("type", type, "text", "Salut NIBIRU", "brand", "demo-bulbuc"));
            slides.draw(slide, canvas, 500, ctx);
        }
        // The brand slide paints the border in the brand colour.
        slides.draw(ScreenService.slide(Map.of("type", "brand", "brand", "demo-bulbuc")), canvas, 0, ctx);
        assertEquals(0xFFE8484F, canvas.getRGB(0, 0));
        assertNotEquals(canvas.getRGB(0, 0), canvas.getRGB(190, 128));
    }

    @Test
    void defaultLifeFileParses() throws Exception {
        ConfigurationSection areas = resource("life.yml").getConfigurationSection("areas");
        assertTrue(areas.getKeys(false).size() >= 10);
        for (String id : areas.getKeys(false)) {
            LifeSpec.Area area = LifeSpec.area(id, areas.getConfigurationSection(id));
            assertFalse(area.npcs().isEmpty(), id + " has no NPCs");
            assertTrue(area.radius() > 0 || area.zone() != null, id + " has no trigger");
            for (LifeSpec.Beat beat : area.scene().beats()) {
                assertTrue(beat.npc().endsWith("*") || area.npcs().containsKey(beat.npc()),
                        id + ": beat for unknown NPC " + beat.npc());
                assertTrue(beat.anim().isEmpty() || Animations.NAMES.contains(beat.anim()), id + ": unknown anim " + beat.anim());
            }
        }
    }

    @Test
    void defaultActivationsParseAndScale() throws Exception {
        ConfigurationSection root = resource("activations.yml").getConfigurationSection("activations");
        assertEquals(5, root.getKeys(false).size());
        for (String id : root.getKeys(false)) {
            Activation a = Activation.parse(id, root.getConfigurationSection(id));
            assertTrue(List.of("conveyor", "vault", "dispatch", "stack", "studio").contains(a.type()), id);
            assertTrue(a.brand().startsWith("demo-"), id + " must use a parody brand id");
            assertEquals(0, a.pointsFor(0));
            assertEquals(a.points(), a.pointsFor(1));
            assertTrue(a.pointsFor(0.01) >= 1);
        }
    }

    @Test
    void defaultScreensUseKnownSlideTypes() throws Exception {
        ConfigurationSection root = resource("screens.yml").getConfigurationSection("screens");
        List<String> known = List.of("text", "image", "frames", "brand", "clock", "next-event", "next-stage", "now-playing", "pulse", "color");
        for (String id : root.getKeys(false)) {
            for (Map<?, ?> raw : root.getConfigurationSection(id).getMapList("playlist")) {
                assertTrue(known.contains(ScreenService.slide(raw).type()), id + ": " + raw);
            }
        }
    }
}
