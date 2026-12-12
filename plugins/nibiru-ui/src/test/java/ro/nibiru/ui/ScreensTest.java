package ro.nibiru.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ScreensTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");
    private static final Instant EVENING = LocalDateTime.parse("2026-12-12T21:05:00").atZone(ZONE).toInstant();
    private final Glyphs glyphs = new Glyphs();

    private static YamlConfiguration yaml(String file) throws Exception {
        return Content.parse(file, Content.bundledText(file));
    }

    private Festival festival() throws Exception {
        return Festival.load(yaml("festival.yml"), yaml("menus.yml"), glyphs);
    }

    private Screens screens(Festival f) throws Exception {
        return new Screens(f, new Schedule(f.shows().values(), ZONE), new Lang(yaml("lang/ro.yml"), yaml("lang/en.yml")), glyphs, ZONE, desk(), desk()::resting);
    }

    private static Desk desk() throws Exception {
        return Desk.load(yaml("desk.yml"));
    }

    private static List<Component> texts(Screen s) {
        List<Component> out = new ArrayList<>(List.of(s.title(), s.exit().label()));
        s.body().forEach(b -> out.add(b.all()));
        s.buttons().forEach(b -> out.add(b.label()));
        s.inputs().forEach(i -> out.add(i.label()));
        return out;
    }

    private static boolean usesArt(Component c) {
        return c.font() != null || c.children().stream().anyMatch(ScreensTest::usesArt);
    }

    @Test
    void everyScreenIsCompleteInBothLanguages() throws Exception {
        Festival f = festival();
        Set<String> keys = yaml("lang/ro.yml").getKeys(true);
        assertEquals(keys, yaml("lang/en.yml").getKeys(true));
        List<Screen> all = screens(f).everyScreen(EVENING);
        assertTrue(all.size() > 200, "only " + all.size());
        for (Screen s : all) {
            assertFalse(s.buttons().isEmpty(), s.id());
            for (Component c : texts(s)) {
                String plain = PlainTextComponentSerializer.plainText().serialize(c);
                assertFalse(plain.isBlank(), s.id() + " has an empty text");
                assertFalse(plain.contains("<"), s.id() + " has an unresolved tag: " + plain);
                assertFalse(keys.contains(plain), s.id() + " shows a raw key: " + plain);
            }
            for (Screen.Button b : s.buttons()) {
                Action a = b.action();
                assertEquals(a, Action.parse(a.key().value()).orElseThrow(), "key doesn't survive the round trip");
            }
        }
    }

    @Test
    void noCustomFontWithoutThePack() throws Exception {
        Festival f = festival();
        Viewer plain = new Viewer("Ana", true, false, false, 0, 0, Set.of(), Set.of(), Viewer.Settings.DEFAULT, EVENING);
        Screens screens = screens(f);
        for (String id : List.of("welcome", "hub", "map", "programme", "passport", "settings")) {
            Screen s = screens.open(id, plain).orElseThrow();
            texts(s).forEach(c -> assertFalse(usesArt(c), id));
        }
        assertTrue(screens.open("control", plain).isEmpty(), "show control is for organisers");
        assertTrue(screens.open("backstage", plain).isEmpty(), "backstage is for organisers");
        assertTrue(screens.open("nope", plain).isEmpty());
    }

    @Test
    void playerNamesAreNeverParsed() throws Exception {
        Festival f = festival();
        Viewer v = new Viewer("<red>x", false, false, false, 0, 0, Set.of(), Set.of(), Viewer.Settings.DEFAULT, EVENING);
        Screen s = screens(f).open("welcome", v).orElseThrow();
        assertTrue(PlainTextComponentSerializer.plainText().serialize(s.body().getFirst().text()).contains("<red>x"));
    }

    @Test
    void mistakesAreReportedTogether() throws Exception {
        YamlConfiguration festival = yaml("festival.yml"), menus = yaml("menus.yml");
        festival.set("shows.wiz-cafealifa.start", "25:99");
        festival.set("shows.asap-imediat.place", "moon");
        festival.set("places.arena.icon", "nope");
        menus.set("menus.hub.columns", 9);
        Festival.Invalid e = assertThrows(Festival.Invalid.class, () -> Festival.load(festival, menus, glyphs));
        assertEquals(5, e.problems.size(), e.getMessage());   // the bad icon also has no stamp art
    }

    @Test
    void deskMistakesAreReportedTogether() throws Exception {
        YamlConfiguration desk = yaml("desk.yml");
        desk.set("colors.pink.color", "pink");
        desk.set("controls.flames.kind", "burn");
        desk.set("controls.lasers.do", List.of(java.util.Map.of("action", true)));      // what YAML makes of an unquoted on
        desk.set("controls.heads.do", List.of(java.util.Map.of("action", "flash")));    // a flash past the gate
        desk.set("looks.one-more.name", "x");
        Festival.Invalid e = assertThrows(Festival.Invalid.class, () -> Desk.load(desk));
        assertEquals(5, e.problems.size(), e.getMessage());
    }

    @Test
    void showControlShowsWhereEverythingStands() throws Exception {
        Desk desk = desk();
        Viewer boss = new Viewer("Ana", false, false, true, 0, 0, Set.of(), Set.of(), Viewer.Settings.DEFAULT, EVENING);
        Desk.State now = new Desk.State(true, List.of(new Stage.Show("arena-main", "x"), new Stage.Show("arena-drop", "x"), new Stage.Show("pyro-demo", "Pyro"),
                new Stage.Show("Not A Key", "x")), "arena-main", new Stage.Running("arena-main", "x", 72, 204), Set.of("lasers"), "gold", "chase", "bars");
        Screen s = screens(festival()).control(now, boss);
        assertEquals("LIVE Plajă pe Nibiru 1:12 / 3:24", PlainTextComponentSerializer.plainText().serialize(s.body().getFirst().text()));
        // Choosing walks through the shows: ours, then the engine's. No looks, and nothing that can't be a click.
        assertEquals("pyro-demo", argument(s, Action.Verb.PICK));
        Desk.State next = new Desk.State(true, now.shows(), "pyro-demo", null, Set.of(), "gold", "chase", "bars");
        assertEquals("arena-main", argument(screens(festival()).control(next, boss), Action.Verb.PICK));
        assertEquals(1, s.buttons().stream().filter(b -> b.action().equals(Action.of(Action.Verb.PLAY))).count());
        assertEquals(desk.controls().size(), s.buttons().stream().filter(b -> b.action().verb() == Action.Verb.PRESS).count());
        for (Screen.Button b : s.buttons()) assertTrue(b.action().verb().backstage(), b.action() + " is not for organisers only");
    }

    private static String argument(Screen s, Action.Verb verb) {
        return s.buttons().stream().map(Screen.Button::action).filter(a -> a.verb() == verb).findFirst().orElseThrow().arg();
    }

    @Test
    void onePassReachesTheWholeRow() {
        assertEquals(List.of(1, 10, 2, 5, 5, 2), Desk.PATTERNS.stream().map(p -> Desk.steps(p, 10)).toList());
        for (String p : Desk.PATTERNS) assertTrue(Desk.steps(p, 0) >= 1, p + " on an empty row");
    }

    @Test
    void clicksFromOutsideAreRejected() {
        for (String bad : List.of("", "op/me", "press/../x", "play/Arena Main", "go/../x", "go/ARENA", "open/map/extra")) assertTrue(Action.parse(bad).isEmpty(), bad);
    }

    @Test
    void mapLineAlwaysEndsAtTheMapsWidth() {
        // Sum of advances = map width, whatever the pins: otherwise the centred map would jump around.
        for (double x : new double[]{-9999, -343, 0, 421, 9999}) {
            Component map = glyphs.map(List.of(new Glyphs.Pin(-300, -200, net.kyori.adventure.text.format.NamedTextColor.RED)),
                    new Glyphs.Pin(x, x, net.kyori.adventure.text.format.NamedTextColor.WHITE));
            assertEquals(240, advance(map));
        }
    }

    private static int advance(Component c) {
        var props = new java.util.Properties();
        try (var in = Glyphs.class.getResourceAsStream("/glyphs.properties")) {
            props.load(in);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        var widths = new java.util.HashMap<String, Integer>();
        props.forEach((k, v) -> {
            String[] p = v.toString().split(",");
            if (p.length == 2 && p[0].length() == 4) widths.put(Character.toString(Integer.parseInt(p[0], 16)), Integer.parseInt(p[1]));
        });
        int sum = 0;
        if (c instanceof TextComponent t) for (char ch : t.content().toCharArray()) sum += widths.getOrDefault(String.valueOf(ch), 0);
        for (Component child : c.children()) sum += advance(child);
        return sum;
    }

    /** Not a check: writes what the game would get, for tools/render_ui.py. */
    @Test
    void dumpForPreviews() throws Exception {
        String target = System.getProperty("ui.dump");
        if (target == null) return;
        Festival f = festival();
        Screens screens = screens(f);
        Set<String> stamps = Set.of("entrance", "foodcourt", "hypeplay", "arena", "planets", "beach", "lunapark");
        List<String> out = new ArrayList<>();
        for (boolean ro : new boolean[]{true, false}) {
            Viewer v = new Viewer("Tester1", ro, true, false, 40, -70, stamps, Set.of("50-de-bani"), Viewer.Settings.DEFAULT, EVENING);
            Viewer boss = new Viewer("Tester1", ro, true, true, 40, -70, stamps, Set.of(), Viewer.Settings.DEFAULT, EVENING);
            List<Screen> all = new ArrayList<>();
            for (String id : List.of("welcome", "hub", "map", "programme", "passport", "games", "food", "settings", "help")) all.add(screens.open(id, v).orElseThrow());
            all.add(screens.place("arena", v).orElseThrow());
            all.add(screens.show("50-de-bani", v).orElseThrow());
            all.add(screens.tour(0, v));
            all.add(screens.roulette(0, v));
            all.add(screens.open("backstage", boss).orElseThrow());
            all.add(screens.manage("asap-imediat", boss).orElseThrow());
            all.add(screens.open("control", boss).orElseThrow());
            for (Screen s : all) out.add(json(s, ro ? "ro" : "en"));
            Component bar = Component.text().append(glyphs.icon("live"), glyphs.space(4), screens.nowLine(v).orElseThrow()).build();
            out.add("{\"id\":\"hud\",\"lang\":\"" + (ro ? "ro" : "en") + "\",\"title\":" + gson(bar) + "}");
        }
        Files.writeString(Path.of(target), "[" + String.join(",\n", out) + "]\n");
    }

    private static String gson(Component c) {
        return GsonComponentSerializer.gson().serialize(c);
    }

    private static String json(Screen s, String lang) {
        List<String> body = s.body().stream().map(b -> "{\"width\":" + b.width() + ",\"text\":" + gson(b.all()) + "}").toList();
        List<String> buttons = s.buttons().stream().map(b -> "{\"width\":" + b.width() + ",\"text\":" + gson(b.label()) + "}").toList();
        List<String> inputs = s.inputs().stream().map(i -> "{\"kind\":\"" + i.getClass().getSimpleName().toLowerCase() + "\",\"text\":" + gson(i.label()) + "}").toList();
        return "{\"id\":\"" + s.id() + "\",\"lang\":\"" + lang + "\",\"title\":" + gson(s.title()) + ",\"columns\":" + s.columns()
                + ",\"body\":[" + String.join(",", body) + "],\"inputs\":[" + String.join(",", inputs) + "],\"buttons\":[" + String.join(",", buttons)
                + "],\"exit\":{\"width\":" + s.exit().width() + ",\"text\":" + gson(s.exit().label()) + "}}";
    }
}
