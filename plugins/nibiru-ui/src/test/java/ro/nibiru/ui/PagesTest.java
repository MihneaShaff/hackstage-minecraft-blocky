package ro.nibiru.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import ro.nibiru.core.api.menu.MenuButton;
import ro.nibiru.core.api.menu.MenuCard;
import ro.nibiru.core.api.menu.MenuPage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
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
        Screens screens = new Screens(f, new Schedule(f.shows().values(), ZONE), lang, glyphs, ZONE, p -> true);
        Pages pages = new Pages(f, lang, glyphs, screens, cards());
        Viewer v = new Viewer("Tester1", true, true, true, 40, -70, Set.of("arena"), Set.of(), Viewer.Settings.DEFAULT, EVENING);
        int built = 0;
        for (Screen s : screens.everyScreen(EVENING)) {
            if (!Pages.fits(s)) continue;
            Sheet p = pages.page(s, v);
            built++;
            assertTrue(p.items.size() <= 155, s.id() + " has " + p.items.size() + " pieces");
            assertTrue(p.zones.stream().anyMatch(z -> s.exit().action().equals(z.action())), s.id() + " has no way out");
            for (Screen.Button b : s.buttons()) {
                // Stamps and pins replace the plain place buttons of the dialog.
                if (Set.of("map", "passport", "settings").contains(s.id())) break;
                assertTrue(p.zones.stream().anyMatch(z -> b.action().equals(z.action())), s.id() + " lost " + b.action());
            }
            for (Sheet.Zone z : p.zones) {
                assertTrue(z.x() >= 0 && z.y() >= 0 && z.x() + z.w() <= Sheet.WIDTH && z.y() + z.h() <= Sheet.HEIGHT, s.id() + " " + z);
            }
            Sheet.Zone hint = p.hintArea;
            if (hint != null) for (Sheet.Zone z : p.zones) {
                assertTrue(z.x() >= hint.x() + hint.w() || hint.x() >= z.x() + z.w() || z.y() >= hint.y() + 8 || hint.y() >= z.y() + z.h(), s.id() + ": text over " + z);
            }
            for (Sheet.Item i : p.items) if (i.mode() == Sheet.Mode.COVER) assertEquals(-Sheet.WIDTH / 2f, i.x(), "the shader needs covers centred");
            for (Sheet.Item i : p.items) assertTrue(i.param() >= 0 && i.param() <= 15 && i.z() <= 0 && i.z() >= -400, s.id() + " " + i);
        }
        assertTrue(built > 200);
    }

    private static Cards cards() throws Exception {
        Cards cards = new Cards();
        cards.scan(List.of(Path.of("src/main/resources/pack")), Files.createTempDirectory("ui-cards"), file -> true);
        assertEquals(List.of(), cards.notes());
        return cards;
    }

    private static Viewer ana() {
        return new Viewer("Ana", true, true, false, 0, 0, Set.of(), Set.of(), Viewer.Settings.DEFAULT, EVENING);
    }

    @Test
    void theWarpPageGroupsWhatIsBuiltAndGrows() throws Exception {
        Lang lang = new Lang(yaml("lang/ro.yml"), yaml("lang/en.yml"));
        YamlConfiguration file = yaml("festival.yml");
        Set<String> listed = new HashSet<>();
        for (String id : file.getConfigurationSection("places").getKeys(false)) {
            assertNotNull(cards().get(file.getString("places." + id + ".art")), id + " has no picture");
            if (file.contains("places." + id + ".area")) listed.add(id);
        }
        assertTrue(listed.size() >= 20);
        // Everything on one page; then only the old places; then so many that it takes three pages.
        assertEquals(List.of(listed), warps(file, lang, Set.of()));
        Set<String> later = Set.of("foodboulevard", "shop", "gamescorner", "zipline", "brandplaza");
        Set<String> now = new HashSet<>(listed);
        now.removeAll(later);
        assertEquals(List.of(now), warps(file, lang, later));
        for (int i = 0; i < 40; i++) file.createSection("places.extra" + i, file.getConfigurationSection("places.beach").getValues(true));
        List<Set<String>> parts = warps(file, lang, Set.of());
        assertEquals(3, parts.size());
        assertEquals(listed.size() + 40, parts.stream().mapToInt(Set::size).sum());
        // A file from an older version: no areas, everything in one group.
        file = yaml("festival.yml");
        file.set("areas", null);
        assertEquals(26, warps(file, lang, Set.of()).stream().mapToInt(Set::size).sum());
    }

    private List<Set<String>> warps(YamlConfiguration file, Lang lang, Set<String> unbuilt) throws Exception {
        Festival f = Festival.load(file, yaml("menus.yml"), glyphs);
        Screens screens = new Screens(f, new Schedule(f.shows().values(), ZONE), lang, glyphs, ZONE, p -> !unbuilt.contains(p.id()));
        Pages pages = new Pages(f, lang, glyphs, screens, cards());
        List<Set<String>> parts = new ArrayList<>();
        Action next = Action.of(Action.Verb.OPEN, "warp");
        do {
            Sheet s = pages.page(screens.open(next.arg(), ana()).orElseThrow(), ana());
            assertTrue(s.items.size() <= 155, s.items.size() + " pieces");
            Set<String> found = new HashSet<>();
            for (Sheet.Zone z : s.zones) {
                assertSame(z, s.at(z.x(), z.y()));
                assertSame(z, s.at(z.x() + z.w() - 1, z.y() + z.h() - 1));
                assertTrue(z.x() >= 0 && z.y() >= 0 && z.x() + z.w() <= Sheet.WIDTH && z.y() + z.h() <= Sheet.HEIGHT, z.toString());
                if (z.action().verb() == Action.Verb.GO) assertTrue(found.add(z.action().arg()));
            }
            assertTrue(Collections.disjoint(found, unbuilt));
            parts.add(found);
            next = s.zones.stream().map(Sheet.Zone::action).filter(a -> a.arg().startsWith("warp-")).reduce((a, b) -> b).orElse(null);
        } while (next != null && !next.arg().equals("warp-1"));
        return parts;
    }

    private static MenuCard card(String art, boolean enabled) {
        return new MenuCard(art, Component.text("Un titlu destul de lung"), Component.text("cuvant ".repeat(40)), Component.text("1 250 puncte si inca"), enabled, p -> { });
    }

    @Test
    void pagesOfOtherModulesFitAnySize() throws Exception {
        Festival f = Festival.load(yaml("festival.yml"), yaml("menus.yml"), glyphs);
        Lang lang = new Lang(yaml("lang/ro.yml"), yaml("lang/en.yml"));
        Pages pages = new Pages(f, lang, glyphs, new Screens(f, new Schedule(f.shows().values(), ZONE), lang, glyphs, ZONE, p -> true), cards());
        Viewer v = new Viewer("Ana", true, true, false, 0, 0, Set.of(), Set.of(), Viewer.Settings.DEFAULT, EVENING);
        for (int count : new int[]{0, 1, 5, 6, 10, 11, 23}) {
            for (int buttons = 0; buttons <= 5; buttons++) {
                List<MenuCard> list = new ArrayList<>();
                for (int i = 0; i < count; i++) list.add(card(List.of("burger", "lock", "no-such-art").get(i % 3), i % 4 != 0));
                MenuPage page = new MenuPage("shop", Component.text("Un titlu foarte foarte lung care nu incape"), Component.text("text ".repeat(60)), list,
                        Collections.nCopies(buttons, new MenuButton(Component.text("Un buton cu text lung"), p -> { })), buttons % 2 == 0 ? null : p -> { });
                Set<String> seen = new HashSet<>();
                for (int part = 0; part < ModuleMenus.parts(page); part++) {
                    Sheet s = pages.module(page, part, 7, "999 999 puncte", v);
                    assertTrue(s.items.size() <= 140, count + " cards: " + s.items.size() + " pieces");
                    for (Sheet.Zone z : s.zones) {
                        assertTrue(z.x() >= 0 && z.y() >= 0 && z.x() + z.w() <= Sheet.WIDTH && z.y() + z.h() <= Sheet.HEIGHT, z.toString());
                        if (z.action() != null) seen.add(z.action().arg());
                        // Nothing you can press may hide behind something else.
                        assertSame(z, s.at(z.x(), z.y()));
                        assertSame(z, s.at(z.x() + z.w() - 1, z.y() + z.h() - 1));
                    }
                }
                for (int i = 0; i < count; i++) assertTrue(seen.contains("7-c" + i));
                for (int i = 0; i < buttons; i++) assertTrue(seen.contains("7-b" + i));
                assertEquals(count + buttons, pages.moduleDialog(page, 7, null, v).buttons().size());
            }
        }
    }

    @Test
    void cardsFromOtherModulesAreFoundAndCheckedAgainstThePack() throws Exception {
        Path module = Files.createTempDirectory("ui-module"), ours = Files.createTempDirectory("ui-ours"), art = module.resolve("assets/food/textures/cards");
        Files.createDirectories(art);
        ImageIO.write(new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB), "png", art.resolve("soup.png").toFile());
        ImageIO.write(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), "png", art.resolve("huge.png").toFile());
        Cards cards = new Cards();
        cards.scan(List.of(module), ours, file -> true);
        assertEquals(Set.of("soup"), cards.all().keySet());
        assertTrue(Files.readString(ours.resolve("assets/ui/font/card/soup.json")).contains("food:cards/soup.png"));
        assertEquals(1, cards.notes().size());
        cards.scan(List.of(module), ours, file -> false);
        assertNull(cards.get("soup"), "players without the new pack would see a box");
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
