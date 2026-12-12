package ro.nibiru.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import ro.nibiru.ui.Action.Verb;
import ro.nibiru.ui.Festival.Place;
import ro.nibiru.ui.Sheet.Mode;
import ro.nibiru.ui.Sheet.Zone;

import java.util.List;
import java.util.Map;

/** Lays a {@link Screen} out as a full-screen page. The words and actions come from the screen, the places and art from here. */
final class Pages {

    private static final TextColor PINK = TextColor.color(0xFF5FB0), GOLD = TextColor.color(0xF5B014), WELL = TextColor.color(0x2B1650),
            SAND = TextColor.color(0x7A4A78), NIGHT = TextColor.color(0x150A26),
            WHITE = NamedTextColor.WHITE, GRAY = NamedTextColor.GRAY;
    private static final int LEFT = 20, TOP = 18, FOOT = 244, FRONT = 399, ROWS = 10;

    private static final Map<String, String> CARD_ART = Map.of("open/programme", "sprite.card_programme", "open/map", "card_map",
            "open/passport", "card_passport", "open/games", "sprite.card_games", "open/food", "sprite.card_food", "tour/0", "sprite.card_tour");
    private static final Map<String, String> PAGE_ART = Map.of("games", "cabinet", "food", "stall", "help", "arrows", "roulette", "stall",
            "manage", "speakers", "settings", "lounger", "programme", "dj", "passport", "nebun");
    private static final Map<String, String> PLACE_ART = Map.ofEntries(Map.entry("entrance", "gate_s"), Map.entry("lunapark", "wheel_s"),
            Map.entry("ferriswheel", "wheel_s"), Map.entry("foodcourt", "stall"), Map.entry("crescent", "stall"), Map.entry("beergarden", "bar"),
            Map.entry("spacetheatre", "planet"), Map.entry("planets", "planet"), Map.entry("hypeplay", "dj"), Map.entry("arena", "speakers"),
            Map.entry("beach", "parasol"), Map.entry("disco", "dj"), Map.entry("maze", "bloom"), Map.entry("chill", "sofa"));
    private static final List<String> ANY_ART = List.of("flamingo", "bloom", "palmlights", "nebun", "lifeguard", "sofa", "arrows", "lounger");

    private final Festival festival;
    private final Lang lang;
    private final Glyphs glyphs;
    private final Screens screens;
    private final Text text;

    Pages(Festival festival, Lang lang, Glyphs glyphs, Screens screens) {
        this.festival = festival;
        this.lang = lang;
        this.glyphs = glyphs;
        this.screens = screens;
        this.text = new Text(glyphs);
    }

    /** Typing needs a real text box, which only the game's own dialogs have. */
    static boolean fits(Screen s) {
        return s.inputs().stream().noneMatch(i -> i instanceof Screen.Input.Text);
    }

    Sheet page(Screen s, Viewer v) {
        Sheet p = new Sheet(s.id(), text);
        p.back = s.exit().action();
        switch (s.id()) {
            case "welcome" -> welcome(p, s);
            case "hub" -> hub(p, s, v);
            case "map" -> map(p, s, v);
            case "programme", "backstage" -> {
                if (s.buttons().size() <= ROWS) programme(p, s, v);
                else simple(p, s, v);
            }
            case "passport" -> passport(p, s, v);
            case "settings" -> settings(p, s, v);
            case "control" -> control(p, s, v);
            default -> simple(p, s, v);
        }
        return p.draw("cursor", Sheet.WIDTH / 2, Sheet.HEIGHT / 2, FRONT, Mode.CURSOR, 0, WHITE);
    }

    private Component say(Viewer v, String key) {
        return lang.get(v.romanian(), key);
    }

    // ------------------------------------------------------------------ scenery

    private static void sky(Sheet p, String picture) {
        p.draw(picture, 0, 0, 0, Mode.COVER, 0, WHITE);
        p.draw("stars0", -6, 2, 2, Mode.PARALLAX, 2, WHITE).draw("stars1", 238, -8, 2, Mode.PARALLAX, 2, WHITE);
        p.draw("stars2", 120, 30, 3, Mode.BLINK, 3, WHITE);
    }

    /** Three widths side by side and a strip below: windows that are not 16:9 see past the edges of the canvas. */
    private static void shore(Sheet p) {
        for (int x = -528; x < 500; x += 512) p.draw("sea", x, 198, 8, Mode.PARALLAX, 3, WHITE);
        p.fill(-600, 268, 1700, 160, 9, SAND);
    }

    private static void beach(Sheet p) {
        shore(p);
        for (int x = -528; x < 500; x += 512) p.draw("crowd", x, 234, 30, Mode.PARALLAX, 8, WHITE);
        p.fill(-600, 273, 1700, 160, 29, NIGHT);
    }

    private static void wheel(Sheet p, int x, int y, int z) {
        for (int i = 0; i < 4; i++) p.draw("sprite.wheel" + i, x, y, z, Mode.FRAME, i, WHITE);
    }

    private static void equalizer(Sheet p, int x, int y, int z) {
        for (int i = 0; i < 4; i++) p.draw("eq" + i, x, y, z, Mode.FRAME, i + 4, WHITE);
    }

    /** A sprite with the middle of its bottom edge at x, y. */
    private static void stand(Sheet p, String sprite, int x, int y, int z, Mode mode, int param) {
        Sheet.Picture art = Sheet.picture("sprite." + sprite);
        p.draw("sprite." + sprite, x - art.width() / 2, y - art.height(), z, mode, param, WHITE);
    }

    private static void bar(Sheet p, int x, int y, int w, double part, int z) {
        p.fill(x, y, w, 6, z, WELL).fill(x, y, (int) Math.round(w * part), 6, z + 1, GOLD).fill(x, y, (int) Math.round(w * part), 2, z + 2, NamedTextColor.YELLOW);
    }

    /** The window most pages share: framed panel, title in its head, way back underneath. */
    private void frame(Sheet p, Screen s, Viewer v) {
        sky(p, "dusk");
        shore(p);
        p.draw("panel.page", LEFT, TOP, 40);
        p.write(p.withoutIcons(s.title()), LEFT + 12, TOP + 6, 60, 360, 2);
        foot(p, s, v);
    }

    private void foot(Sheet p, Screen s, Viewer v) {
        p.button("small", "normal", LEFT, FOOT, 80, s.exit().label(), s.exit().action(), null);
        // Only the client knows how long the key's name is. Centred, a wrong guess changes nothing.
        p.lineCentered(say(v, "canvas.keys"), LEFT + 165, FOOT + 7, 80, 300);
    }

    // ------------------------------------------------------------------ the two front pages

    private void welcome(Sheet p, Screen s) {
        sky(p, "sky");
        wheel(p, 352, 34, 6);
        beach(p);
        stand(p, "palm", 252, 232, 12, Mode.PARALLAX, 4);
        stand(p, "gate", 352, 246, 20, Mode.PARALLAX, 6);
        p.draw("logo", 30, 18, 60, Mode.FLOAT, 0, WHITE);
        int y = p.write(s.body().getFirst().text(), 32, 62, 60, 206, 1) + 6;
        for (Screen.Button b : s.buttons()) {
            p.button("big", y < 104 ? "main" : "normal", 30, y, 80, b.label(), b.action(), b.hint());
            y += 29;
        }
        p.button("big", "normal", 30, y, 80, s.exit().label(), s.exit().action(), null);
    }

    private void hub(Sheet p, Screen s, Viewer v) {
        sky(p, "sky");
        wheel(p, 318, 4, 6);
        beach(p);
        stand(p, "palmlights", 190, 130, 7, Mode.PARALLAX, 3);
        p.draw("logo", 154, 8, 34, Mode.FLOAT, 2, WHITE);

        p.draw("panel.side", 12, 34, 40);
        long got = festival.stampPlaces().stream().filter(x -> v.stamps().contains(x.id())).count();
        int all = festival.stampPlaces().size();
        p.line(Component.text(v.name(), GOLD), 24, 44, 60, 100);
        p.line(Component.text(got + "/" + all + " ").color(WHITE).append(say(v, "canvas.stamps").color(GRAY)), 24, 57, 60, 100);
        bar(p, 24, 69, 100, all == 0 ? 0 : (double) got / all, 60);
        int cards = 0, side = 210;
        p.button("small", "normal", 24, side, 80, say(v, "close"), s.exit().action(), s.exit().label());
        for (Screen.Button b : s.buttons()) {
            String art = CARD_ART.get(b.action().key().value());
            if (art != null && cards < 6) {
                int x = 148 + cards % 3 * 108, y = 50 + cards / 3 * 88;
                card(p, x, y, art, b);
                cards++;
            } else if (side > 80) {
                side -= 24;
                p.button("small", "normal", 24, side, 80, b.label(), b.action(), b.hint());
            }
        }
        if (side > 158) stand(p, "nebun", 74, 158, 60, Mode.PLAIN, 0);
        p.draw("panel.tag", 184, 230, 60);
        equalizer(p, 192, 236, 62);
        p.hintArea = new Zone(217, 237, 400, 10, null, screens.nowLine(v).orElseGet(() -> say(v, "hub.quiet")));
        p.hintLine = 208;
    }

    private void card(Sheet p, int x, int y, String art, Screen.Button b) {
        Sheet.Picture size = Sheet.picture(art);
        p.draw("card.normal", x, y, 70).draw("card.hover", x, y, 74, Mode.HOVER, 0, WHITE);
        p.draw(art, x + 52 - size.width() / 2, y + 31 - size.height() / 2, 80);
        p.lineCentered(b.label(), x + 52, y + 66, 90, 96);
        p.zone(x, y, 104, 84, b.action(), b.hint());
    }

    // ------------------------------------------------------------------ map, programme, passport, settings

    private void map(Sheet p, Screen s, Viewer v) {
        int mapX = 12, mapY = 30, sideX = 334;
        sky(p, "dusk");
        p.write(p.withoutIcons(s.title()), mapX + 2, 8, 60, 300, 2);
        p.draw("site", mapX, mapY, 40);
        for (Place place : festival.places().values()) {
            int[] at = glyphs.onMap(place.x(), place.z(), 300, 203);
            int x = mapX + 3 + at[0] - 4, y = mapY + 3 + at[1] - 9;
            int z = 60 + at[1] / 8;                 // pins further south overlap the ones behind them
            p.draw("pin", x, y, z, Mode.PLAIN, 0, place.stamp() ? place.color() : GRAY).draw("pin.hover", x, y, z + 40, Mode.HOVER, 0, WHITE);
            boolean got = v.stamps().contains(place.id());
            var words = Component.text().append(screens.name(place, v), Component.newline(), Component.newline(),
                    Lang.parse(place.about().in(v.romanian())).colorIfAbsent(WHITE), Component.newline(), Component.newline());
            if (place.stamp()) words.append(say(v, got ? "canvas.stamp.yes" : "canvas.stamp.no"), Component.newline(), Component.newline());
            p.zone(x, y, 9, 10, Action.of(Verb.GO, place.id()), words.append(say(v, "canvas.map.go")).build());
        }
        int[] you = glyphs.onMap(v.x(), v.z(), 300, 203);
        p.draw("you", mapX + 3 + you[0] - 6, mapY + 3 + you[1] - 6, 130, Mode.BLINK, 0, WHITE);
        p.draw("panel.side", sideX, mapY, 40);
        var tip = Component.text();
        screens.nearest(v).ifPresent(near -> tip.append(lang.get(v.romanian(), "map.here",
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.component("place", screens.name(near, v))), Component.newline(), Component.newline()));
        p.hintArea = new Zone(sideX + 10, mapY + 12, 106, 180, null, tip.append(say(v, "canvas.map.tip")).build());
        p.button("small", "normal", sideX + 12, FOOT, 80, s.exit().label(), s.exit().action(), null);
    }

    private void programme(Sheet p, Screen s, Viewer v) {
        frame(p, s, v);
        int y = TOP + 28;
        for (Screen.Button b : s.buttons()) {
            p.draw("button.row.row", 28, y, 70).draw("button.row.hover", 28, y, 74, Mode.PULSE, 0, WHITE);
            p.line(b.label(), 36, y + 5, 90, 232);
            p.zone(28, y, 248, 19, b.action(), b.hint());
            y += 19;
        }
        p.hintArea = new Zone(290, TOP + 38, 160, 60, null, s.body().getFirst().text());
        stand(p, "dj", 368, TOP + 204, 60, Mode.PLAIN, 0);
        for (int i = 0; i < 4; i++) equalizer(p, 324 + i * 24, TOP + 128, 60);
    }

    private void passport(Sheet p, Screen s, Viewer v) {
        frame(p, s, v);
        List<Place> all = festival.stampPlaces();
        for (int i = 0; i < Math.min(12, all.size()); i++) {
            Place place = all.get(i);
            boolean got = v.stamps().contains(place.id());
            int x = 30 + i % 4 * 68, y = TOP + 34 + i / 4 * 58;
            p.draw(got ? "slot.full" : "slot.empty", x, y, 70).draw("slot.hover", x, y, 72, Mode.HOVER, 0, WHITE);
            p.glyph(glyphs.draw(got ? "stamp." + place.icon() : "stamp.empty", got ? place.color() : TextColor.color(0x6B5A8C)), 25, 7, x + 19, y + 3, 80);
            Component name = text.plain(screens.name(place, v)).color(got ? WHITE : TextColor.color(0x8C7AB0));
            p.writeCentered(name, x + 32, y + (text.wrap(name, 60).size() > 1 ? 28 : 33), 80, 60, 1);
            p.zone(x, y, 64, 48, Action.of(Verb.PLACE, place.id()), Component.text().append(screens.name(place, v), Component.newline(), Component.newline(),
                    Lang.parse(place.about().in(v.romanian())).colorIfAbsent(WHITE), Component.newline(), Component.newline(),
                    say(v, got ? "canvas.stamp.yes" : "canvas.stamp.no")).build());
        }
        long got = all.stream().filter(x -> v.stamps().contains(x.id())).count();
        p.writeCentered(Component.text(got + "/" + all.size(), GOLD), 380, TOP + 36, 60, 130, 3);
        bar(p, 316, TOP + 68, 128, all.isEmpty() ? 0 : (double) got / all.size(), 60);
        p.hintArea = new Zone(316, TOP + 84, 130, 120, null, say(v, got == all.size() ? "passport.done" : "passport.hint"));
    }

    private void settings(Sheet p, Screen s, Viewer v) {
        frame(p, s, v);
        int y = TOP + 40;
        for (Screen.Input input : s.inputs()) {
            p.line(input.label().colorIfAbsent(WHITE), 40, y + 5, 60, 200);
            if (input instanceof Screen.Input.Toggle t) {
                p.draw(t.on() ? "toggle.on" : "toggle.off", 250, y, 70);
                p.zone(36, y - 3, 250, 22, Action.of(Verb.SET, t.key() + (t.on() ? "-off" : "-on")), null);
                y += 30;
            } else if (input instanceof Screen.Input.Choice c) {
                y += 20;
                int x = 36;
                for (Screen.Input.Option o : c.options()) {
                    p.button("small", o.id().equals(c.selected()) ? "main" : "normal", x, y, 70, o.label(), Action.of(Verb.SET, c.key() + "-" + o.id()), null);
                    x += 104;
                }
                y += 34;
            }
        }
        stand(p, "lounger", 392, TOP + 130, 60, Mode.PLAIN, 0);
        stand(p, "flamingo", 392, TOP + 206, 64, Mode.FLOAT, 4);
    }

    // ------------------------------------------------------------------ show control

    /**
     * A light desk along the bottom edge and nothing behind it: an open menu looks south, and south of the FOH is the
     * stage. Whoever runs the show sees it over the desk.
     */
    private void control(Sheet p, Screen s, Viewer v) {
        Desk.State now = screens.switches();
        p.fill(-600, 121, 1700, 1, 30, PINK).fill(-600, 122, 1700, 300, 30, NIGHT).fill(8, 137, 464, 3, 40, WELL);
        if (now.running() != null) p.fill(8, 137, (int) Math.round(464 * now.running().part()), 3, 42, GOLD);
        p.line(p.withoutIcons(s.title()), 8, 126, 60, 112).line(s.body().getFirst().text(), 124, 126, 60, 348);
        int looks = 0, colors = 0, controls = 0, patterns = 0, animations = 0;
        for (Screen.Button b : s.buttons()) {
            String arg = b.action().arg();
            switch (b.action().verb()) {
                case PICK -> p.button("mid", "normal", 8, 143, 70, b.label(), b.action(), b.hint());
                case HALT -> p.button("small", "normal", 112, 167, 70, b.label(), b.action(), b.hint());
                case BLACKOUT -> p.button("small", "normal", 216, 167, 70, b.label(), b.action(), b.hint());
                case PLAY -> {
                    if (arg.isEmpty()) p.button("small", "main", 8, 167, 70, b.label(), b.action(), b.hint());
                    else chip(p, 148 + 66 * looks++, 144, now.running() != null && now.running().id().equals(arg), b);
                }
                case COLOR -> {
                    int x = 324 + 25 * colors++;
                    if (arg.equals(now.color())) p.fill(x - 2, 168, 24, 20, 70, WHITE);
                    p.fill(x, 170, 20, 16, 72, tint(b)).zone(x - 2, 168, 24, 20, b.action(), b.hint());
                }
                case PRESS -> chip(p, 8 + 66 * controls++, 191, now.lit().contains(arg), b);
                case PATTERN -> chip(p, 8 + 66 * patterns++, 213, arg.equals(now.pattern()), b);
                case SCREENS -> chip(p, 8 + 66 * animations++, 235, arg.equals(now.screens()), b);
                default -> { }
            }
        }
        p.button("small", "normal", 364, 234, 70, s.exit().label(), s.exit().action(), null);
        p.hintArea = new Zone(8, 259, 464, 10, null, say(v, "control.tip"));
        p.hintLine = 464;
    }

    private TextColor tint(Screen.Button b) {
        return screens.desk().colors().get(b.action().arg()).color();
    }

    private static void chip(Sheet p, int x, int y, boolean on, Screen.Button b) {
        p.button("chip", on ? "main" : "normal", x, y, 70, b.label(), b.action(), b.hint());
    }

    // ------------------------------------------------------------------ everything else

    private void simple(Sheet p, Screen s, Viewer v) {
        frame(p, s, v);
        boolean many = s.buttons().size() > 8;
        int y = TOP + 36, width = many ? 410 : 268;
        for (Screen.Body b : s.body()) y = p.write(b.text(), 36, y, 60, width, 1) + 6;
        y += 4;
        int columns = many ? 3 : s.columns() == 1 ? 1 : 2, step = columns == 1 ? 30 : 25, i = 0;
        for (Screen.Button b : s.buttons()) {
            int x = 34 + i % columns * 138;
            p.button(columns == 1 ? "big" : "mid", i == 0 && !many && columns == 1 ? "main" : "normal", x, y + i / columns * step, 80, text.white(b.label()), b.action(), b.hint());
            i++;
        }
        int below = y + (s.buttons().size() + columns - 1) / columns * step + 4;
        if (s.buttons().stream().anyMatch(b -> b.hint() != null)) p.hintArea = new Zone(36, Math.min(below, TOP + 194), width, 20, null, null);
        if (many) return;
        String art = art(s);
        if (Sheet.picture("sprite." + art).height() < 60) stand(p, art, 382, TOP + 146, 60, Mode.FLOAT, 1);
        else stand(p, art, 382, TOP + 170, 60, Mode.PLAIN, 0);
    }

    private static String art(Screen s) {
        String page = PAGE_ART.get(s.id());
        if (page != null) return page;
        // A place, a show or a tour stop: the picture of where it is.
        String place = s.place() != null ? s.place()
                : s.buttons().stream().map(Screen.Button::action).filter(a -> a.verb() == Verb.GO).map(Action::arg).findFirst().orElse(s.id());
        return PLACE_ART.getOrDefault(place, ANY_ART.get(Math.floorMod(place.hashCode(), ANY_ART.size())));
    }
}
