package ro.nibiru.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import ro.nibiru.ui.Action.Verb;
import ro.nibiru.ui.Festival.Place;
import ro.nibiru.ui.Schedule.Slot;
import ro.nibiru.ui.Screen.Body;
import ro.nibiru.ui.Screen.Button;
import ro.nibiru.ui.Screen.Input;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** Builds every window from the content and one {@link Viewer}. No Bukkit calls. */
final class Screens {

    private static final int BODY = 260, WIDE = 200, HALF = 132, THIRD = 98;
    private static final int BANNER_HEIGHT = 78, STAMP = 25, STAMPS_PER_ROW = 6, PROGRAMME_ROWS = 10, MISSING_SHOWN = 6;
    private static final TextColor PINK = TextColor.color(0xFF5FB0), LOCKED = TextColor.color(0x55506A);
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private final Festival festival;
    private final Schedule schedule;
    private final Lang lang;
    private final Glyphs glyphs;
    private final ZoneId zone;
    private final Desk desk;
    private final Supplier<Desk.State> switches;

    Screens(Festival festival, Schedule schedule, Lang lang, Glyphs glyphs, ZoneId zone, Desk desk, Supplier<Desk.State> switches) {
        this.festival = festival;
        this.schedule = schedule;
        this.lang = lang;
        this.glyphs = glyphs;
        this.zone = zone;
        this.desk = desk;
        this.switches = switches;
    }

    /** The screen behind {@code open/<id>}, or empty if there is none (or it's not for this viewer). */
    Optional<Screen> open(String id, Viewer v) {
        return Optional.ofNullable(switch (id) {
            case "map" -> map(v);
            case "programme" -> programme(v);
            case "passport" -> passport(v);
            case "settings" -> settings(v);
            case "backstage" -> v.organiser() ? backstage(v) : null;
            case "control" -> v.organiser() ? control(switches.get(), v) : null;
            default -> {
                Festival.Menu menu = festival.menus().get(id);
                yield menu == null ? null : menu(menu, v);
            }
        });
    }

    // ------------------------------------------------------------------ menus.yml

    private Screen menu(Festival.Menu m, Viewer v) {
        TagResolver tags = TagResolver.resolver(
                Placeholder.unparsed("player", v.name()),
                Placeholder.unparsed("stamps", String.valueOf(collected(v))),
                Placeholder.unparsed("total", String.valueOf(festival.stampPlaces().size())),
                Placeholder.component("live", nowLine(v).orElseGet(() -> lang.get(v.romanian(), "hub.quiet"))));
        List<Body> body = new ArrayList<>();
        Component words = Lang.parse(m.body().in(v.romanian()), tags);
        body.add(m.banner() && v.art() ? under(glyphs.draw("banner.welcome", NamedTextColor.WHITE), BANNER_HEIGHT, words) : new Body(words, BODY));
        int width = m.columns() == 1 ? WIDE : m.columns() == 2 ? HALF : THIRD;
        List<Button> buttons = new ArrayList<>();
        for (Festival.Button b : m.buttons()) buttons.add(button(b, width, v, tags));
        if (m.id().equals("hub") && v.organiser()) {
            buttons.add(new Button(label(v, "mega", text(v, "backstage.title").color(NamedTextColor.GOLD)), null, width, Action.of(Verb.OPEN, "backstage")));
        }
        return new Screen(m.id(), title(v, m.icon(), Lang.parse(m.title().in(v.romanian()))), body, List.of(), buttons,
                m.columns(), button(m.exit(), WIDE, v, tags));
    }

    private Button button(Festival.Button b, int width, Viewer v, TagResolver tags) {
        if (b.text() == null) return place(festival.places().get(b.action().arg()), width, v);
        Component hint = b.hint() == null ? null : Lang.parse(b.hint().in(v.romanian()), tags);
        return new Button(label(v, b.icon(), Lang.parse(b.text().in(v.romanian()), tags)), hint, width, b.action());
    }

    private Button place(Place p, int width, Viewer v) {
        return new Button(label(v, p.icon(), name(p, v)), Lang.parse(p.about().in(v.romanian())), width, Action.of(Verb.PLACE, p.id()));
    }

    // ------------------------------------------------------------------ map and places

    private Screen map(Viewer v) {
        var words = Component.text();
        nearest(v).ifPresent(p -> words.append(lang.get(v.romanian(), "map.here", Placeholder.component("place", name(p, v))), Component.newline()));
        // The map fills the window, so the buttons under it start below the fold on a 1080p screen. Say so.
        words.append(text(v, "map.tip"));
        Body page = new Body(words.build(), BODY);
        if (v.art()) {
            List<Glyphs.Pin> pins = festival.stampPlaces().stream().map(p -> new Glyphs.Pin(p.x(), p.z(), p.color())).toList();
            page = new Body(Component.text().append(glyphs.map(pins, new Glyphs.Pin(v.x(), v.z(), NamedTextColor.WHITE)), Component.newline()).build(), page.text(), BODY);
        }
        List<Button> buttons = festival.stampPlaces().stream().map(p -> place(p, THIRD, v)).toList();
        return new Screen("map", title(v, "map", text(v, "map.title")), List.of(page), List.of(), buttons, 3, back(v, "hub"));
    }

    Optional<Place> nearest(Viewer v) {
        return festival.places().values().stream().min(Comparator.comparingDouble(p -> Math.hypot(p.x() - v.x(), p.z() - v.z())));
    }

    Optional<Screen> place(String id, Viewer v) {
        Place p = festival.places().get(id);
        if (p == null) return Optional.empty();
        List<Body> body = new ArrayList<>();
        body.add(new Body(Lang.parse(p.about().in(v.romanian())), BODY));
        List<Button> buttons = new ArrayList<>();
        buttons.add(new Button(label(v, "pin", text(v, "place.go")), null, WIDE, Action.of(Verb.GO, id)));
        schedule.today(v.now()).stream().filter(s -> s.show().place().equals(id)).findFirst().ifPresent(s -> {
            boolean live = s.live(v.now());
            body.add(new Body(lang.get(v.romanian(), live ? "place.live" : "place.next",
                    Placeholder.component("title", showTitle(s, v)), Placeholder.unparsed("time", clock(live ? s.end() : s.start()))), BODY));
            buttons.add(new Button(label(v, s.show().icon(), showTitle(s, v)), null, WIDE, Action.of(Verb.SHOW, s.show().id())));
        });
        return Optional.of(new Screen("place", title(v, p.icon(), name(p, v)), body, List.of(), buttons, 1, back(v, "map")));
    }

    // ------------------------------------------------------------------ programme

    private Screen programme(Viewer v) {
        Set<String> listed = new HashSet<>();   // a daily show can be live now and start again within 24 hours
        List<Slot> slots = schedule.today(v.now()).stream().filter(s -> listed.add(s.show().id())).toList();
        List<Button> buttons = new ArrayList<>();
        for (Slot s : slots.subList(0, Math.min(PROGRAMME_ROWS, slots.size()))) buttons.add(row(s, v, Verb.SHOW));
        if (buttons.isEmpty()) buttons.add(new Button(label(v, "map", text(v, "map.title")), null, WIDE, Action.of(Verb.OPEN, "map")));
        Component intro = text(v, slots.isEmpty() ? "programme.none" : "programme.tip");
        return new Screen("programme", title(v, "clock", text(v, "programme.title")), List.of(new Body(intro, BODY)), List.of(),
                buttons, 1, back(v, "hub"));
    }

    /** One programme line: time, icon, title, plus LIVE or "in 25 min" and a bell when a reminder is set. */
    private Button row(Slot s, Viewer v, Verb verb) {
        boolean live = s.live(v.now());
        var line = Component.text();
        line.append(live ? text(v, "programme.live").color(NamedTextColor.RED).decorate(TextDecoration.BOLD)
                : Component.text(clock(s.start()), NamedTextColor.YELLOW)).append(Component.text("  "));
        if (v.art()) line.append(glyphs.icon(s.show().icon())).append(glyphs.space(3));
        line.append(showTitle(s, v));
        long minutes = minutes(v.now(), s.start());
        if (!live && minutes <= 60) {
            line.append(Component.text("  ")).append(lang.get(v.romanian(), "programme.sooner",
                    Placeholder.unparsed("left", left(minutes))).color(NamedTextColor.GRAY));
        } else if (!s.start().atZone(zone).toLocalDate().equals(v.now().atZone(zone).toLocalDate())) {
            line.append(Component.text("  ")).append(text(v, "programme.tomorrow").color(NamedTextColor.GRAY));
        }
        if (v.reminders().contains(s.show().id()) && v.art()) line.append(glyphs.space(5)).append(glyphs.icon("bell"));
        return new Button(line.build(), when(s, v), BODY, Action.of(verb, s.show().id()));
    }

    Optional<Screen> show(String id, Viewer v) {
        return schedule.current(id, v.now()).map(s -> {
            boolean live = s.live(v.now()), reminded = v.reminders().contains(id);
            List<Body> body = new ArrayList<>();
            body.add(new Body(Lang.parse(s.show().about().in(v.romanian())), BODY));
            body.add(new Body(when(s, v), BODY));
            if (!live && minutes(v.now(), s.start()) < 24 * 60) {
                body.add(new Body(lang.get(v.romanian(), "show.starts", Placeholder.unparsed("left", left(minutes(v.now(), s.start())))), BODY));
            }
            List<Button> buttons = new ArrayList<>();
            buttons.add(new Button(label(v, "pin", text(v, "place.go")), null, WIDE, Action.of(Verb.GO, s.show().place())));
            if (!live) buttons.add(new Button(label(v, reminded ? "belloff" : "bell", text(v, reminded ? "show.unremind" : "show.remind")), null, WIDE, Action.of(Verb.REMIND, id)));
            return new Screen("show", title(v, live ? "live" : s.show().icon(), showTitle(s, v)), body, List.of(), buttons, 1, back(v, "programme"));
        });
    }

    private Component when(Slot s, Viewer v) {
        return lang.get(v.romanian(), "show.when", Placeholder.unparsed("start", clock(s.start())), Placeholder.unparsed("end", clock(s.end())),
                Placeholder.component("place", name(festival.places().get(s.show().place()), v)));
    }

    /** The line of the event bar and of the main menu: a live show, otherwise the next one. */
    Optional<Component> nowLine(Viewer v) {
        return headline(v.now(), 0).map(s -> headline(s, v));
    }

    /** Several live shows take turns, 8 seconds each. {@code withinMinutes} hides a next show further away (0 = never). */
    Optional<Slot> headline(Instant now, int withinMinutes) {
        List<Slot> live = schedule.live(now);
        if (!live.isEmpty()) return Optional.of(live.get((int) (now.getEpochSecond() / 8 % live.size())));
        return schedule.next(now).filter(s -> withinMinutes == 0 || minutes(now, s.start()) <= withinMinutes);
    }

    Component headline(Slot s, Viewer v) {
        boolean live = s.live(v.now());
        return lang.get(v.romanian(), live ? "hud.live" : "hud.next", Placeholder.component("title", showTitle(s, v)),
                Placeholder.component("place", name(festival.places().get(s.show().place()), v)),
                Placeholder.unparsed("left", left(minutes(v.now(), live ? s.end() : s.start()))));
    }

    // ------------------------------------------------------------------ passport

    private long collected(Viewer v) {
        return festival.stampPlaces().stream().filter(p -> v.stamps().contains(p.id())).count();
    }

    private Screen passport(Viewer v) {
        List<Place> all = festival.stampPlaces();
        List<Place> missing = all.stream().filter(p -> !v.stamps().contains(p.id())).toList();
        Component progress = lang.get(v.romanian(), "passport.progress", Placeholder.unparsed("stamps", String.valueOf(collected(v))),
                Placeholder.unparsed("total", String.valueOf(all.size())));
        Component hint = text(v, missing.isEmpty() ? "passport.done" : "passport.hint");
        List<Body> body = new ArrayList<>();
        body.add(v.art() ? new Body(Component.text().append(stampPage(all, v), Component.newline()).build(), progress, BODY) : new Body(progress, BODY));
        List<Button> buttons = new ArrayList<>();
        for (Place p : missing.subList(0, Math.min(MISSING_SHOWN, missing.size()))) buttons.add(place(p, THIRD, v));
        if (buttons.isEmpty()) buttons.add(new Button(label(v, "map", text(v, "map.title")), null, HALF, Action.of(Verb.OPEN, "map")));
        else hint = Component.text().append(hint, Component.newline(), text(v, "passport.missing")).build();
        body.add(new Body(hint, BODY));
        return new Screen("passport", title(v, "pass", text(v, "passport.title")), body, List.of(), buttons, Math.min(3, buttons.size()), back(v, "hub"));
    }

    private Component stampPage(List<Place> all, Viewer v) {
        var page = Component.text();
        for (int i = 0; i < all.size(); i++) {
            Place p = all.get(i);
            boolean got = v.stamps().contains(p.id());
            page.append(got ? glyphs.draw("stamp." + p.icon(), p.color()) : glyphs.draw("stamp.empty", LOCKED));
            boolean rowEnd = i % STAMPS_PER_ROW == STAMPS_PER_ROW - 1 || i == all.size() - 1;
            page.append(rowEnd ? Glyphs.clear(STAMP) : glyphs.space(10));
            if (rowEnd && i < all.size() - 1) page.append(Component.newline());
        }
        return page.build();
    }

    // ------------------------------------------------------------------ food, tour, settings

    Screen roulette(int index, Viewer v) {
        Festival.Food f = festival.foods().get(index);
        List<Body> body = List.of(
                new Body(Lang.parse(f.name().in(v.romanian())).colorIfAbsent(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD), BODY),
                new Body(Lang.parse(f.quip().in(v.romanian())).colorIfAbsent(NamedTextColor.GRAY), BODY));
        List<Button> buttons = List.of(
                new Button(label(v, "pin", text(v, "place.go")), null, HALF, Action.of(Verb.GO, f.place())),
                new Button(label(v, "dice", text(v, "roulette.again")), null, HALF, Action.of(Verb.ROULETTE)));
        return new Screen("roulette", title(v, "food", text(v, "roulette.title")), body, List.of(), buttons, 2, back(v, "food"));
    }

    Screen tour(int stop, Viewer v) {
        Place p = festival.places().get(festival.tour().get(stop));
        boolean last = stop == festival.tour().size() - 1;
        Component title = lang.get(v.romanian(), "tour.title", Placeholder.unparsed("n", String.valueOf(stop + 1)),
                Placeholder.unparsed("total", String.valueOf(festival.tour().size())));
        List<Body> body = List.of(new Body(name(p, v).decorate(TextDecoration.BOLD), BODY), new Body(Lang.parse(p.about().in(v.romanian())), BODY));
        Button next = last ? new Button(label(v, "check", text(v, "tour.finish")), null, WIDE, Action.of(Verb.TOUR, "done"))
                : new Button(label(v, "play", text(v, "tour.next")), Lang.parse(festival.places().get(festival.tour().get(stop + 1)).name().in(v.romanian())),
                WIDE, Action.of(Verb.TOUR, String.valueOf(stop + 1)));
        Button exit = new Button(label(v, last ? "back" : "close", text(v, last ? "close" : "tour.stop")), null, WIDE, Action.of(Verb.CLOSE));
        return new Screen("tour", title(v, p.icon(), title), body, List.of(), List.of(next), 1, exit, p.id());
    }

    private Screen settings(Viewer v) {
        List<Input> inputs = List.of(
                new Input.Toggle("hud", text(v, "settings.hud"), v.settings().hud()),
                new Input.Toggle("effects", text(v, "settings.effects"), v.settings().effects()),
                new Input.Choice("language", text(v, "settings.language"), List.of(new Input.Option("auto", text(v, "settings.auto")),
                        new Input.Option("ro", Component.text("Română")), new Input.Option("en", Component.text("English"))), v.settings().language()));
        Button save = new Button(label(v, "check", text(v, "settings.save")), null, WIDE, Action.of(Verb.SAVE));
        return new Screen("settings", title(v, "gear", text(v, "settings.title")), List.of(), inputs, List.of(save), 1, back(v, "hub"));
    }

    // ------------------------------------------------------------------ backstage

    private Screen backstage(Viewer v) {
        List<Button> buttons = new ArrayList<>();
        buttons.add(new Button(label(v, "mega", text(v, "backstage.announce").color(NamedTextColor.GOLD)), null, BODY, Action.of(Verb.ANNOUNCE)));
        buttons.add(new Button(label(v, "disco", text(v, "control.title").color(NamedTextColor.GOLD)), null, BODY, Action.of(Verb.OPEN, "control")));
        // Every show once, whichever run is live or next.
        festival.shows().keySet().stream().map(id -> schedule.current(id, v.now())).flatMap(Optional::stream)
                .sorted(Comparator.comparing(Slot::start)).forEach(s -> buttons.add(row(s, v, Verb.MANAGE)));
        return new Screen("backstage", title(v, "mega", text(v, "backstage.title")), List.of(new Body(text(v, "backstage.body"), BODY)),
                List.of(), buttons, 1, back(v, "hub"));
    }

    Optional<Screen> manage(String id, Viewer v) {
        return schedule.current(id, v.now()).map(s -> {
            List<Body> body = new ArrayList<>();
            body.add(new Body(when(s, v), BODY));
            if (s.changed()) body.add(new Body(text(v, "backstage.changed"), BODY));
            if (s.show().stage() != null) {
                body.add(new Body(lang.get(v.romanian(), "backstage.show", Placeholder.component("title", showName(s.show().stage(), switches.get(), v))), BODY));
            }
            List<Button> buttons = new ArrayList<>();
            boolean live = s.live(v.now());
            buttons.add(new Button(label(v, live ? "close" : "live", text(v, live ? "backstage.stop" : "backstage.start")), null, HALF, Action.of(live ? Verb.STOP : Verb.START, id)));
            buttons.add(new Button(label(v, "clock", text(v, "backstage.reset")), null, HALF, Action.of(Verb.RESET, id)));
            buttons.add(new Button(text(v, "backstage.earlier"), null, HALF, Action.of(Verb.EARLIER, id)));
            buttons.add(new Button(text(v, "backstage.later"), null, HALF, Action.of(Verb.LATER, id)));
            return new Screen("manage", title(v, s.show().icon(), showTitle(s, v)), body, List.of(), buttons, 2, back(v, "backstage"));
        });
    }

    Screen announce(Viewer v) {
        return new Screen("announce", title(v, "mega", text(v, "backstage.announce")), List.of(),
                List.of(new Input.Text("message", text(v, "backstage.message"), 100)),
                List.of(new Button(label(v, "mega", text(v, "backstage.send")), null, WIDE, Action.of(Verb.ANNOUNCE, "send"))), 1, back(v, "backstage"));
    }

    // ------------------------------------------------------------------ show control

    /** The state the page was last asked to show. */
    Desk.State switches() {
        return switches.get();
    }

    Desk desk() {
        return desk;
    }

    Screen control(Desk.State now, Viewer v) {
        Stage.Running on = now.running();
        Component line = !now.ready() ? text(v, "control.missing") : on == null ? text(v, "control.free")
                : lang.get(v.romanian(), "control.running", Placeholder.component("title", showName(on.id(), now, v)),
                Placeholder.unparsed("at", timer(on.at())), Placeholder.unparsed("length", timer(on.length())));
        List<Button> buttons = new ArrayList<>();
        buttons.add(new Button(label(v, "stage", showName(now.picked(), now, v).colorIfAbsent(NamedTextColor.WHITE)), text(v, "control.hint.pick"), THIRD,
                Action.of(Verb.PICK, following(now))));
        buttons.add(new Button(label(v, "play", text(v, "control.start").color(NamedTextColor.WHITE)), text(v, "control.hint.start"), THIRD, Action.of(Verb.PLAY)));
        buttons.add(new Button(text(v, "control.stop").color(NamedTextColor.RED), text(v, "control.hint.stop"), THIRD, Action.of(Verb.HALT)));
        buttons.add(new Button(text(v, "control.blackout").color(NamedTextColor.GRAY), text(v, "control.hint.blackout"), THIRD, Action.of(Verb.BLACKOUT)));
        desk.looks().values().forEach(l -> buttons.add(toggle(l.name(), l.hint(), Action.of(Verb.PLAY, l.id()), on != null && on.id().equals(l.id()), v)));
        desk.colors().values().forEach(c -> buttons.add(new Button(Lang.parse(c.name().in(v.romanian())).color(c.color()),
                lang.get(v.romanian(), "control.hint.color", Placeholder.component("color", Lang.parse(c.name().in(v.romanian())).color(c.color()))),
                THIRD, Action.of(Verb.COLOR, c.id()))));
        desk.controls().values().forEach(c -> buttons.add(toggle(c.name(), c.hint(), Action.of(Verb.PRESS, c.id()), now.lit().contains(c.id()), v)));
        for (String p : Desk.PATTERNS) {
            buttons.add(toggle(text(v, "control.pattern." + p), text(v, "control.hint.pattern"), Action.of(Verb.PATTERN, p), p.equals(now.pattern())));
        }
        for (String s : Desk.SCREENS) {
            buttons.add(toggle(text(v, "control.screen." + s), text(v, "control.hint.screen"), Action.of(Verb.SCREENS, s), s.equals(now.screens())));
        }
        return new Screen("control", title(v, "disco", text(v, "control.title")), List.of(new Body(line, BODY)), List.of(), buttons, 3, back(v, "backstage"));
    }

    private static Button toggle(Words name, Words hint, Action action, boolean on, Viewer v) {
        return toggle(Lang.parse(name.in(v.romanian())), hint == null ? null : Lang.parse(hint.in(v.romanian())), action, on);
    }

    private static Button toggle(Component name, Component hint, Action action, boolean on) {
        return new Button(name.color(on ? NamedTextColor.YELLOW : NamedTextColor.WHITE), hint, THIRD, action);
    }

    /** Our own name for a show, the engine's if it isn't in desk.yml. */
    private Component showName(String id, Desk.State now, Viewer v) {
        Desk.Look known = desk.shows().getOrDefault(id, desk.looks().get(id));
        if (known != null) return Lang.parse(known.name().in(v.romanian()));
        return Component.text(now.shows().stream().filter(s -> s.id().equals(id)).map(Stage.Show::name).findFirst().orElse(id));
    }

    /** The show after the chosen one: first those of desk.yml, then whatever else NibiruEvents has. */
    private String following(Desk.State now) {
        Set<String> all = new LinkedHashSet<>(desk.shows().keySet());
        now.shows().stream().map(Stage.Show::id).filter(id -> !desk.looks().containsKey(id) && id.matches("[a-z0-9_-]{1,64}")).forEach(all::add);
        List<String> order = List.copyOf(all);
        return order.get((order.indexOf(now.picked()) + 1) % order.size());
    }

    private static String timer(int seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    // ------------------------------------------------------------------ helpers

    private Component text(Viewer v, String key) {
        return lang.get(v.romanian(), key);
    }

    Component name(Place p, Viewer v) {
        return Lang.parse(p.name().in(v.romanian())).colorIfAbsent(p.color());
    }

    private static Component showTitle(Slot s, Viewer v) {
        return Lang.parse(s.show().title().in(v.romanian()));
    }

    private Component title(Viewer v, String icon, Component text) {
        Component bold = text.colorIfAbsent(PINK).decorate(TextDecoration.BOLD);
        return v.art() ? Component.text().append(glyphs.icon(icon), glyphs.space(4), bold).build() : bold;
    }

    private Component label(Viewer v, String icon, Component text) {
        return v.art() && icon != null ? Component.text().append(glyphs.icon(icon), glyphs.space(3), text).build() : text;
    }

    /** A picture with its words in one block: separate blocks cost 18 px of window height each. */
    private Body under(Component glyph, int height, Component words) {
        return new Body(Component.text().append(glyph, Glyphs.clear(height)).build(), words, BODY);
    }

    private Button back(Viewer v, String to) {
        return new Button(label(v, "back", text(v, "back")), null, WIDE, Action.of(Verb.OPEN, to));
    }

    String clock(Instant at) {
        return CLOCK.format(at.atZone(zone));
    }

    /** Rounded up, so a show starting in 20 seconds says 1 min and never 0. */
    static long minutes(Instant from, Instant to) {
        return Math.max(0, (Duration.between(from, to).toSeconds() + 59) / 60);
    }

    private static String left(long minutes) {
        if (minutes < 60) return minutes + " min";
        return minutes % 60 == 0 ? minutes / 60 + " h" : minutes / 60 + " h " + minutes % 60 + " min";
    }

    /** Every screen × language × with and without art, as an organiser sees it. For {@code /nibiru ui check} and the tests. */
    List<Screen> everyScreen(Instant now) {
        List<Screen> all = new ArrayList<>();
        for (boolean romanian : new boolean[]{true, false}) {
            for (boolean art : new boolean[]{true, false}) {
                Set<String> some = Set.copyOf(festival.tour());
                Viewer v = new Viewer("Nebunul", romanian, art, true, -13.5, 34.5, some, festival.shows().keySet(), Viewer.Settings.DEFAULT, now);
                festival.menus().keySet().forEach(id -> all.add(open(id, v).orElseThrow()));
                Festival.BUILT_IN.stream().sorted().forEach(id -> all.add(open(id, v).orElseThrow()));
                festival.places().keySet().forEach(id -> all.add(place(id, v).orElseThrow()));
                festival.shows().keySet().forEach(id -> {
                    show(id, v).ifPresent(all::add);
                    manage(id, v).ifPresent(all::add);
                });
                for (int i = 0; i < festival.tour().size(); i++) all.add(tour(i, v));
                for (int i = 0; i < festival.foods().size(); i++) all.add(roulette(i, v));
                all.add(announce(v));
                String show = desk.shows().keySet().iterator().next(), look = desk.looks().keySet().iterator().next();
                all.add(control(new Desk.State(true, List.of(new Stage.Show(show, show), new Stage.Show("other", "Another show")), "other",
                        new Stage.Running(look, look, 7, 16), desk.controls().keySet(), desk.colors().keySet().iterator().next(), "chase", "wave"), v));
            }
        }
        return all;
    }
}
