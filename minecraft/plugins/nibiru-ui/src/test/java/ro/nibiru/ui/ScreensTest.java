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
        return new Screens(f, new Schedule(f.shows().values(), ZONE), new Lang(yaml("lang/ro.yml"), yaml("lang/en.yml")), glyphs, ZONE, p -> true);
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
    void aKeyMissingOnTheServerComesFromTheJar() {
        var old = new org.bukkit.configuration.file.YamlConfiguration();
        var jar = new org.bukkit.configuration.file.YamlConfiguration();
        jar.set("canvas.stamps", "stampile");
        old.setDefaults(jar);
        assertEquals(net.kyori.adventure.text.Component.text("stampile"), new Lang(old, old).get(true, "canvas.stamps"));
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
    void placesThatAreNotBuiltAreLeftOut() throws Exception {
        Festival f = festival();
        Screens screens = new Screens(f, new Schedule(f.shows().values(), ZONE), new Lang(yaml("lang/ro.yml"), yaml("lang/en.yml")), glyphs, ZONE, p -> !p.id().equals("zipline"));
        Viewer v = new Viewer("Ana", true, true, false, 212, 244, Set.of(), Set.of(), Viewer.Settings.DEFAULT, EVENING);
        for (String id : List.of("games", "warp")) {
            List<String> places = screens.open(id, v).orElseThrow().buttons().stream().map(b -> b.action().arg()).toList();
            assertTrue(places.contains("gamescorner") && !places.contains("zipline"), id + " " + places);
        }
        assertEquals("gamescorner", screens.nearest(v).orElseThrow().id());
    }

    /** The organizers' words: a resort, no diacritics. Comments are for us, so only values count. */
    @Test
    void playersReadResortAndNoDiacritics() throws Exception {
        List<String> values = new ArrayList<>();
        for (String file : List.of("festival.yml", "menus.yml", "lang/ro.yml", "lang/en.yml", "config.yml", "paper-plugin.yml")) {
            YamlConfiguration yaml = yaml(file);
            for (String key : yaml.getKeys(true)) if (!key.matches("name|main|bootstrapper|dependencies.*|authors") && !yaml.isConfigurationSection(key)) values.add(String.valueOf(yaml.get(key)));
        }
        for (String lang : List.of("ro_ro", "en_us")) values.add(Content.bundledText("pack/assets/ui/lang/" + lang + ".json"));
        for (Screen.Button b : UiBootstrap.launcher().buttons()) values.add(String.valueOf(b.label()));
        for (String value : values) {
            assertFalse(value.toLowerCase().matches("(?s).*(festival|nibiru(?!/)|beach, please|plaja, te rog).*"), value);
            assertTrue(value.chars().allMatch(c -> c < 0x250 ? c < 0x80 || c == 0xB7 : c >= 0x2000 && "\u2013\u2014\u201c\u201d\u201e".indexOf(c) < 0), "diacritics: " + value);
        }
    }

    @Test
    void onlyFilesNobodyEditedFollowTheJar() throws Exception {
        List<String> history = Content.bundledText("text-history.txt").lines().toList(), log = new ArrayList<>();
        for (String file : List.of("config.yml", "festival.yml", "menus.yml", "lang/ro.yml", "lang/en.yml")) {
            assertTrue(history.contains(Content.fingerprint(Content.bundledText(file)) + " " + file), "run tools/text_history.py: " + file);
        }
        Path folder = Files.createTempDirectory("ui-files");
        Content.update(folder, log::add);
        assertEquals(List.of(), log, "a new server has nothing to report");
        assertEquals(Content.bundledText("menus.yml"), Files.readString(folder.resolve("menus.yml")));

        // The texts of 0.2.2, saved by a Windows editor: never edited, so they are replaced.
        Files.writeString(folder.resolve("lang/ro.yml"), Files.readString(Path.of("src/test/resources/ro-0.2.2.yml")).replace("\n", "\r\n"));
        // Edited, and older than ours: kept and reported. Edited, and of this version: kept without a word.
        Files.writeString(folder.resolve("menus.yml"), "menus: {}\n");
        Files.writeString(folder.resolve("festival.yml"), Content.bundledText("festival.yml") + "# mine\n");
        Content.update(folder, log::add);
        assertEquals(Content.bundledText("lang/ro.yml"), Files.readString(folder.resolve("lang/ro.yml")));
        assertEquals("menus: {}\n", Files.readString(folder.resolve("menus.yml")));
        assertTrue(Files.readString(folder.resolve("festival.yml")).endsWith("# mine\n"));
        assertEquals(2, log.size(), log.toString());
        assertTrue(log.stream().anyMatch(l -> l.startsWith("lang/ro.yml updated")) && log.stream().anyMatch(l -> l.startsWith("menus.yml was edited")), log.toString());
        assertEquals(Content.bundledText("menus.yml"), Files.readString(folder.resolve("new/menus.yml")));
    }

    @Test
    void noCustomFontWithoutThePack() throws Exception {
        Festival f = festival();
        Viewer plain = new Viewer("Ana", true, false, false, 0, 0, Set.of(), Set.of(), Viewer.Settings.DEFAULT, EVENING);
        Screens screens = screens(f);
        for (String id : List.of("welcome", "hub", "map", "warp", "programme", "passport", "settings")) {
            Screen s = screens.open(id, plain).orElseThrow();
            texts(s).forEach(c -> assertFalse(usesArt(c), id));
        }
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
    void clicksFromOutsideAreRejected() {
        for (String bad : List.of("", "op/me", "go/../x", "go/ARENA", "open/map/extra")) assertTrue(Action.parse(bad).isEmpty(), bad);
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
            for (String id : List.of("welcome", "hub", "map", "warp", "programme", "passport", "games", "food", "settings", "help")) all.add(screens.open(id, v).orElseThrow());
            all.add(screens.place("arena", v).orElseThrow());
            all.add(screens.show("50-de-bani", v).orElseThrow());
            all.add(screens.tour(0, v));
            all.add(screens.roulette(0, v));
            all.add(screens.open("backstage", boss).orElseThrow());
            all.add(screens.manage("asap-imediat", boss).orElseThrow());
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
