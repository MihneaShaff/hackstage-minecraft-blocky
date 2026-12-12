package ro.nibiru.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PagesTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final Instant EVENING = LocalDateTime.parse("2026-12-12T21:05:00").atZone(ZONE).toInstant();
    private final Glyphs glyphs = new Glyphs();

    private static YamlConfiguration yaml(String file) throws Exception {
        return Content.parse(file, Content.bundledText(file));
    }

    @Test
    void everyPageStaysOnTheCanvasAndCanBeLeft() throws Exception {
        Festival f = Festival.load(yaml("festival.yml"), yaml("menus.yml"), glyphs);
        Lang lang = new Lang(yaml("lang/ro.yml"), yaml("lang/en.yml"));
        Desk desk = Desk.load(yaml("desk.yml"));
        // Everything lit and a show halfway: the most the desk ever draws.
        Desk.State live = new Desk.State(true, java.util.List.of(), "arena-main", new Stage.Running("arena-main", "x", 100, 204), desk.controls().keySet(), "pink", "all", "idle");
        Screens screens = new Screens(f, new Schedule(f.shows().values(), ZONE), lang, glyphs, ZONE, desk, () -> live);
        Pages pages = new Pages(f, lang, glyphs, screens);
        Viewer v = new Viewer("Tester1", true, true, true, 40, -70, Set.of("arena"), Set.of(), Viewer.Settings.DEFAULT, EVENING);
        int built = 0;
        for (Screen s : screens.everyScreen(EVENING)) {
            if (!Pages.fits(s)) continue;
            Sheet p = pages.page(s, v);
            built++;
            assertTrue(p.items.size() <= 130, s.id() + " has " + p.items.size() + " pieces");
            assertTrue(p.zones.stream().anyMatch(z -> s.exit().action().equals(z.action())), s.id() + " has no way out");
            for (Screen.Button b : s.buttons()) {
                // Stamps and pins replace the plain place buttons of the dialog.
                if (Set.of("map", "passport", "settings").contains(s.id())) break;
                assertTrue(p.zones.stream().anyMatch(z -> b.action().equals(z.action())), s.id() + " lost " + b.action());
            }
            for (Sheet.Zone z : p.zones) {
                assertTrue(z.x() >= 0 && z.y() >= 0 && z.x() + z.w() <= Sheet.WIDTH && z.y() + z.h() <= Sheet.HEIGHT, s.id() + " " + z);
            }
            for (Sheet.Item i : p.items) assertTrue(i.param() >= 0 && i.param() <= 15 && i.z() <= 0 && i.z() >= -400, s.id() + " " + i);
        }
        assertTrue(built > 200);
    }

    @Test
    void textIsMeasuredLikeTheClientDoes() {
        Text text = new Text(glyphs);
        assertEquals(4 + 6 + 2, text.fit(Component.text("t!a"), 100).width());
        assertEquals(12 + 3, text.fit(Component.text("t!a").decorate(TextDecoration.BOLD), 100).width());
        assertEquals(2, text.wrap(Component.text("unu doi"), 25).size());
        assertEquals(2, text.wrap(Component.text("unu\ndoi"), 200).size());
        assertTrue(text.fit(Component.text("Roller Coaster"), 40).width() <= 41);
    }
}
