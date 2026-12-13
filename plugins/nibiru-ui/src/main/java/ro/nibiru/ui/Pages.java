package ro.nibiru.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import ro.nibiru.ui.Action.Verb;
import ro.nibiru.ui.Festival.Place;
import ro.nibiru.ui.Sheet.Mode;
import ro.nibiru.ui.Sheet.Zone;

import ro.nibiru.core.api.menu.MenuButton;
import ro.nibiru.core.api.menu.MenuCard;
import ro.nibiru.core.api.menu.MenuPage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lays a {@link Screen} out as a full-screen page. The words and actions come from the screen, the places and art from here. */
final class Pages {

    private static final TextColor PINK = TextColor.color(0xFF5FB0), GOLD = TextColor.color(0xF5B014), WELL = TextColor.color(0x2B1650),
            SAND = TextColor.color(0xF4D8A0), NIGHT = TextColor.color(0x150A26),
            WHITE = NamedTextColor.WHITE, GRAY = NamedTextColor.GRAY;
    private static final int LEFT = 20, TOP = 18, FOOT = 244, FRONT = 399, ROWS = 10;

    private static final Map<String, String> CARD_ART = Map.of("open/warp", "card_warp", "open/programme", "sprite.card_programme", "open/map", "card_map",
            "open/passport", "card_passport", "open/games", "sprite.card_games", "open/food", "sprite.card_food");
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
    private final Cards cards;

    Pages(Festival festival, Lang lang, Glyphs glyphs, Screens screens, Cards cards) {
        this.festival = festival;
        this.lang = lang;
        this.glyphs = glyphs;
        this.screens = screens;
        this.text = new Text(glyphs);
        this.cards = cards;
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
            default -> {
                if (s.id().startsWith("warp")) warp(p, s, v);
                else simple(p, s, v);
            }
        }
        return cursor(p);
    }

    private static Sheet cursor(Sheet p) {
        return p.draw("cursor", Sheet.WIDTH / 2, Sheet.HEIGHT / 2, FRONT, Mode.CURSOR, 0, WHITE);
    }

    private Component say(Viewer v, String key) {
        return lang.get(v.romanian(), key);
    }

    // ------------------------------------------------------------------ scenery

    private static final int HORIZON = 198;

    /**
     * Sunrise over the sea, behind every page: the sun at {@code sun}, clouds, ships crossing the sky and the beach below.
     * Three widths of sea side by side and a strip below, because windows that are not 16:9 see past the edges of the canvas.
     */
    private static void sunrise(Sheet p, int sun) {
        p.cover("sky", 0);
        p.draw("sun", sun - 74, HORIZON - 76, 2, Mode.PARALLAX, 1, WHITE);
        p.draw("cloud0", 4, 26, 3, Mode.PARALLAX, 2, WHITE).draw("cloud1", 392, 12, 3, Mode.PARALLAX, 2, WHITE).draw("cloud2", 236, 84, 3, Mode.PARALLAX, 3, WHITE);
        ship(p, "saucer", 112, 0, true);
        ship(p, "shuttle", 8, 1, false);
        ship(p, "pod", 150, 5, true);
        ship(p, "saucer", 62, 2, false);
        ship(p, "shuttle", 136, 3, true);
        for (int x = -528; x < 500; x += 512) p.draw("sea", x, HORIZON, 8, Mode.PARALLAX, 3, WHITE);
        p.draw("glitter", sun - 45, HORIZON, 9, Mode.PARALLAX, 2, WHITE);
        p.fill(-600, 268, 1700, 160, 10, SAND);
    }

    /** {@code lane} (0-7) sets where it starts and how fast it is. */
    private static void ship(Sheet p, String kind, int y, int lane, boolean leftwards) {
        String picture = "ship." + kind + (leftwards ? ".left" : "");
        p.draw(picture, (Sheet.WIDTH - Sheet.picture(picture).width()) / 2, y, 5, Mode.DRIFT, lane + (leftwards ? 8 : 0), WHITE);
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
        sunrise(p, 240);
        p.draw("panel.page", LEFT, TOP, 40);
        p.write(p.withoutIcons(s.title()), LEFT + 12, TOP + 6, 60, 360, 2);
        foot(p, s, v);
    }

    private void foot(Sheet p, Screen s, Viewer v) {
        p.button("small", "normal", LEFT, FOOT, 80, s.exit().label(), s.exit().action(), null);
        // Only the client knows how long the key's name is. Centred, a wrong guess changes nothing.
        keys(p, v, LEFT + 108, FOOT + 1);
    }

    private void keys(Sheet p, Viewer v, int x, int y) {
        p.draw("panel.keys", x, y, 40).lineCentered(say(v, "canvas.keys"), x + 70, y + 5, 60, 130);
    }

    // ------------------------------------------------------------------ the two front pages

    private void welcome(Sheet p, Screen s) {
        sunrise(p, 356);
        wheel(p, 352, 34, 6);
        stand(p, "palm", 252, 240, 12, Mode.PARALLAX, 4);
        stand(p, "flamingo", 268, 266, 24, Mode.PARALLAX, 7);
        stand(p, "gate", 352, 246, 20, Mode.PARALLAX, 6);
        p.draw("logo", 30, 18, 60, Mode.FLOAT, 0, WHITE);
        p.draw("panel.greet", 24, 56, 40);
        int y = p.write(s.body().getFirst().text(), 34, 63, 60, 204, 1) + 10;
        for (Screen.Button b : s.buttons()) {
            p.button("big", y < 110 ? "main" : "normal", 30, y, 80, b.label(), b.action(), b.hint());
            y += 29;
        }
        p.button("big", "normal", 30, y, 80, s.exit().label(), s.exit().action(), null);
    }

    private void hub(Sheet p, Screen s, Viewer v) {
        sunrise(p, 142);
        wheel(p, 318, 4, 6);
        stand(p, "palmlights", 190, 130, 7, Mode.PARALLAX, 3);
        stand(p, "lounger", 448, 268, 12, Mode.PARALLAX, 4);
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

    // ------------------------------------------------------------------ pages of other modules (ModuleMenus)

    private static final int CARD = 84, GAP = 6, PER_ROW = 5;

    /** {@code part} is the screenful of cards to show, {@code balance} the text of the top right corner or null. */
    Sheet module(MenuPage page, int part, int serial, String balance, Viewer v) {
        Sheet p = new Sheet(page.id(), text);
        sunrise(p, 240);
        p.back = page.back() == null ? null : ModuleMenus.action(serial, "back");

        Action leave = page.back() == null ? Action.of(Verb.CLOSE) : p.back;
        p.draw("button.back.normal", 12, 8, 70).draw("button.back.hover", 12, 8, 74, Mode.PULSE, 0, WHITE);
        p.glyph(glyphs.icon(page.back() == null ? "close" : "back"), 11, 9, 19, 26, 80).zone(12, 8, 25, 50, leave, say(v, page.back() == null ? "close" : "back"));
        p.draw("panel.head", 40, 8, 40);
        p.headline(p.withoutIcons(page.title()).colorIfAbsent(PINK), 49, 14, 60, 308);
        // The line under the title gives way to the text of the card under the mouse.
        p.hintArea = new Zone(49, 34, 308, 20, null, page.text().colorIfAbsent(WHITE));
        p.hintRows = 2;

        if (balance != null) {
            p.draw("panel.coin", 370, 8, 40);
            p.glyph(glyphs.icon("coin"), 11, 9, 377, 13, 60);
            p.line(Component.text(balance, GOLD), 392, 15, 60, 72);
        }
        int parts = ModuleMenus.parts(page);
        if (parts > 1) {
            p.button("key", "normal", 370, 36, 70, glyphs.icon("left"), ModuleMenus.action(serial, "prev"), null);
            p.button("key", "normal", 446, 36, 70, glyphs.icon("right"), ModuleMenus.action(serial, "next"), null);
            p.draw("panel.part", 394, 36, 40);
            p.lineCentered(Component.text((part + 1) + " / " + parts, WHITE), 419, 43, 60, 44);
        }

        int from = part * ModuleMenus.PER_PAGE, shown = Math.min(ModuleMenus.PER_PAGE, page.cards().size() - from);
        int rows = (shown + PER_ROW - 1) / PER_ROW, top = 66 + (page.cards().size() > PER_ROW ? 0 : 40);
        for (int i = 0; i < shown; i++) {
            int inRow = Math.min(PER_ROW, shown - i / PER_ROW * PER_ROW);
            // A part that is not full keeps the grid of the others, so cards don't jump while turning pages.
            int left = parts > 1 ? 16 : (Sheet.WIDTH - inRow * (CARD + GAP) + GAP) / 2;
            menuCard(p, page.cards().get(from + i), left + i % PER_ROW * (CARD + GAP), top + i / PER_ROW * (CARD + GAP), ModuleMenus.action(serial, "c" + (from + i)));
        }
        if (rows == 0 && text.wrap(page.text(), 308).size() > 2) {
            p.draw("panel.note", 133, 92, 40);
            p.write(page.text().colorIfAbsent(WHITE), 143, 100, 60, 194, 1, 6);
        }

        int count = page.buttons().size(), x = (Sheet.WIDTH - count * 92 + 4) / 2;
        for (int i = 0; i < count; i++) {
            MenuButton b = page.buttons().get(i);
            p.button("five", "normal", x + i * 92, 245, 90, b.label().colorIfAbsent(WHITE), ModuleMenus.action(serial, "b" + i), null);
        }
        if (count == 0) {
            keys(p, v, 170, 246);
        }
        return cursor(p);
    }

    private void menuCard(Sheet p, MenuCard c, int x, int y, Action click) {
        Mode look = c.enabled() ? Mode.PLAIN : Mode.GRAY;
        p.draw("card.small.normal", x, y, 70, look, 0, WHITE);
        if (c.enabled()) p.draw("card.small.hover", x, y, 72, Mode.HOVER, 0, WHITE);
        picture(p, c.art(), x + CARD / 2, y + 5, look);
        int badge = Math.min(text.fit(c.badge(), CARD - 12).width(), CARD - 12);
        if (badge > 0) {
            int left = x + (CARD - badge) / 2 - 3;
            p.fill(left - 1, y + 47, badge + 7, 13, 84, c.enabled() ? GOLD : GRAY).fill(left, y + 48, badge + 5, 11, 85, NIGHT);
            p.line(c.badge().colorIfAbsent(GOLD), left + 3, y + 50, 90, CARD - 12);
        }
        Component title = c.enabled() ? c.title().colorIfAbsent(WHITE) : text.plain(c.title()).color(GRAY);
        p.lineCentered(title, x + CARD / 2, y + 67, 90, CARD - 8);
        Component words = c.text().colorIfAbsent(WHITE);
        if (p.tooLong(c.title(), CARD - 8)) words = Component.text().append(c.title().colorIfAbsent(GOLD), Component.text(": ", GRAY), words).build();
        p.zone(x, y, CARD, CARD, click, words);
    }

    /** A card picture, or an icon four times bigger, in a square of 48 with the middle of its top edge at x, y. */
    private void picture(Sheet p, String name, int x, int y, Mode look) {
        Cards.Art art = cards.get(name);
        if (art != null) p.art(art, x - art.width() / 2, y + (Cards.SIZE - art.height()) / 2, 80, look);
        else p.glyph(glyphs.icon(glyphs.has("icon." + name) ? name : "star"), 11, 9, x - 22, y + 2, 80, 4, look);
    }

    /** The same page as a window of the game, for players without the pack. All cards at once: these windows scroll. */
    Screen moduleDialog(MenuPage page, int serial, String balance, Viewer v) {
        List<Screen.Body> body = new ArrayList<>();
        if (text.fit(page.text(), 9999).width() > 0) body.add(new Screen.Body(page.text(), 260));
        if (balance != null) body.add(new Screen.Body(Component.text(balance, GOLD), 260));
        List<Screen.Button> buttons = new ArrayList<>();
        for (int i = 0; i < page.cards().size(); i++) {
            MenuCard c = page.cards().get(i);
            var label = Component.text().append(c.enabled() ? c.title().colorIfAbsent(WHITE) : text.plain(c.title()).color(GRAY));
            if (text.fit(c.badge(), 200).width() > 0) label.append(Component.text("  "), c.badge().colorIfAbsent(GOLD));
            buttons.add(new Screen.Button(label.build(), c.text(), 150, ModuleMenus.action(serial, "c" + i)));
        }
        for (int i = 0; i < page.buttons().size(); i++) buttons.add(new Screen.Button(page.buttons().get(i).label(), null, 150, ModuleMenus.action(serial, "b" + i)));
        Screen.Button exit = new Screen.Button(say(v, page.back() == null ? "close" : "back"), null, 200,
                page.back() == null ? Action.of(Verb.CLOSE) : ModuleMenus.action(serial, "back"));
        return new Screen(page.id(), page.title(), body, List.of(), buttons, 2, exit);
    }

    // ------------------------------------------------------------------ warp

    private static final int TILE = 56, BAND = 77, BANDS = 3, BANDS_TOP = 38, MOST = 8;

    /** One neighbourhood, or a part of one with more than {@link #MOST} places: a coloured frame with a tile for every place. */
    private record Block(Festival.Area area, List<Place> places) {
        int width() {
            return places.size() * TILE + 6;
        }
    }

    /** Fills rows from left to right in the order of the file, so a new place or neighbourhood needs no layout work. */
    private static List<List<Block>> rows(List<Festival.Area> areas) {
        List<List<Block>> rows = new ArrayList<>();
        int free = 0;
        for (Festival.Area a : areas) {
            for (int from = 0; from < a.places().size(); from += MOST) {
                Block b = new Block(a, a.places().subList(from, Math.min(from + MOST, a.places().size())));
                if (b.width() > free) {
                    rows.add(new ArrayList<>());
                    free = Sheet.WIDTH - 4;
                }
                rows.getLast().add(b);
                free -= b.width() + 4;
            }
        }
        return rows;
    }

    private void warp(Sheet p, Screen s, Viewer v) {
        sunrise(p, 240);
        List<List<Block>> all = rows(screens.destinations());
        int parts = Math.max(1, (all.size() + BANDS - 1) / BANDS), part = s.id().equals("warp") ? 0 : Math.min(Integer.parseInt(s.id().substring(5)), parts) - 1;
        part = Math.max(0, part);
        p.button("key", "normal", 8, 8, 70, Component.empty(), s.exit().action(), s.exit().label()).glyph(glyphs.icon("back"), 11, 9, 13, 14, 80);
        p.draw("panel.warp", 34, 4, 40);
        p.headline(p.withoutIcons(s.title()), 43, 11, 60, 150);
        // Nothing under the mouse: what this page is. On a tile: what is there.
        p.hintArea = new Zone(200, 9, parts > 1 ? 214 : 264, 20, null, say(v, "warp.tip"));
        p.hintRows = 2;
        if (parts > 1) {
            p.button("key", "normal", 422, 7, 70, glyphs.icon("left"), Action.of(Verb.OPEN, "warp-" + (part == 0 ? parts : part)), null);
            p.button("key", "normal", 447, 7, 70, glyphs.icon("right"), Action.of(Verb.OPEN, "warp-" + (part + 1 == parts ? 1 : part + 2)), null);
        }
        List<List<Block>> shown = all.subList(Math.min(all.size(), part * BANDS), Math.min(all.size(), (part + 1) * BANDS));
        int y = BANDS_TOP + (BANDS - shown.size()) * BAND / 2;
        for (List<Block> row : shown) {
            int x = (Sheet.WIDTH - row.stream().mapToInt(b -> b.width() + 4).sum() + 4) / 2;
            for (Block b : row) {
                TextColor color = b.area.color();
                p.fill(x, y, b.width(), BAND - 3, 40, color).fill(x + 1, y + 1, b.width() - 2, BAND - 5, 41, TextColor.lerp(.72f, color, NIGHT));
                p.line(Lang.parse(b.area.name().in(v.romanian())).colorIfAbsent(color), x + 5, y + 2, 60, b.width() - 8);
                for (int i = 0; i < b.places.size(); i++) tile(p, b.places.get(i), x + 3 + i * TILE, y + 11, color, v);
                x += b.width() + 4;
            }
            y += BAND;
        }
    }

    private void tile(Sheet p, Place place, int x, int y, TextColor color, Viewer v) {
        p.draw("tile", x, y, 70, Mode.PLAIN, 0, color).draw("tile.hover", x, y, 72, Mode.HOVER, 0, WHITE);
        picture(p, place.art(), x + TILE / 2, y - 3, Mode.PLAIN);
        Component name = text.plain(screens.name(place, v)).color(WHITE);
        boolean two = text.wrap(name, TILE - 4).size() > 1;
        p.writeCentered(name, x + TILE / 2, y + (two ? 43 : 47), 90, TILE - 4, 1);
        p.zone(x, y, TILE, 62, Action.of(Verb.GO, place.id()), Component.text().append(screens.name(place, v), Component.text(": ", GRAY),
                Lang.parse(place.about().in(v.romanian())).colorIfAbsent(WHITE)).build());
    }

    // ------------------------------------------------------------------ map, programme, passport, settings

    private void map(Sheet p, Screen s, Viewer v) {
        int mapX = 12, mapY = 30, sideX = 334;
        sunrise(p, 240);
        p.draw("panel.name", mapX, 3, 40);
        p.headline(p.withoutIcons(s.title()), mapX + 9, 7, 60, 218);
        p.draw("site", mapX, mapY, 40);
        for (Place place : festival.places().values()) {
            if (!screens.built(place.id()) || !glyphs.onMap(place.x(), place.z())) continue;     // the new quarter is south of the picture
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

    // ------------------------------------------------------------------ everything else

    private void simple(Sheet p, Screen s, Viewer v) {
        frame(p, s, v);
        boolean many = s.buttons().size() > 8;
        int y = TOP + 36, width = many ? 410 : 268;
        for (Screen.Body b : s.body()) y = p.write(b.text(), 36, y, 60, width, 1) + 6;
        y += 4;
        int columns = many ? 3 : s.columns() == 1 && s.buttons().size() <= 4 ? 1 : 2, step = columns == 1 ? 30 : 25, i = 0;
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
