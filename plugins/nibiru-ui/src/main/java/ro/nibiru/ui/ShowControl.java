package ro.nibiru.ui;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import ro.nibiru.core.api.clock.WallClock;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** The switches behind the show control page: starts and stops shows and drives the manual desk. Main thread only. */
final class ShowControl implements Stage.Cues {

    enum Answer { OK, MISSING, BUSY }

    interface Titles {
        void show(Collection<? extends Player> to, Words title, Words subtitle, double staySeconds);
    }

    private static final int FLASH_GAP = 7;                 // ticks between flashes: 3 a second at most
    private static final int FLASHES = 6, FLASH_EVERY = 8;
    private static final int PASS = 24;                     // ticks for one pass over a row
    private static final long COUNT_IN_MILLIS = 1000;

    private final JavaPlugin plugin;
    private final WallClock clock;
    private final Predicate<Player> effects;
    private final Titles titles;
    private final Map<String, BukkitRunnable> passes = new HashMap<>();
    private final Set<String> lit = new HashSet<>();

    private Desk desk;
    private Stage stage;
    private LedScreens screens;
    private String picked, color, pattern = Desk.PATTERNS.getFirst();
    private int lastFlash = -FLASH_GAP;
    private boolean wasRunning, unusable;

    ShowControl(JavaPlugin plugin, WallClock clock, Predicate<Player> effects, Titles titles) {
        this.plugin = plugin;
        this.clock = clock;
        this.effects = effects;
        this.titles = titles;
    }

    /** New content of desk.yml. What is lit stays lit only if its switch still exists. */
    void use(Desk desk) {
        this.desk = desk;
        if (picked == null || !desk.shows().containsKey(picked)) picked = desk.shows().keySet().iterator().next();
        if (color == null || !desk.colors().containsKey(color)) color = desk.colors().keySet().iterator().next();
        lit.retainAll(desk.controls().keySet());
    }

    /** Finds the two optional plugins, also when they start after us or start again. Called once a second. */
    void pulse() {
        PluginManager plugins = Bukkit.getPluginManager();
        if (screens == null && plugins.isPluginEnabled("BetterModel")) screens = new LedScreens();
        if (screens != null) screens.catchUp();
        if (stage != null && !stage.alive()) stage = null;
        if (stage == null && !unusable && plugins.isPluginEnabled("NibiruEvents")) {
            try {
                stage = new EventsStage(this);
                plugin.getLogger().info("Show control is connected to NibiruEvents: " + stage.shows().size() + " shows");
            } catch (IllegalStateException e) {
                // enabled, but its API isn't up yet: next second
            } catch (LinkageError e) {
                unusable = true;
                plugin.getLogger().warning("Show control is off: this NibiruEvents has a different API (" + e.getMessage() + ")");
            }
        }
        // The engine turns everything off when a show ends, our switches have to follow.
        boolean running = stage != null && stage.running().isPresent();
        if (wasRunning && !running) lit.clear();
        wasRunning = running;
    }

    void close() {
        cancelPasses();
        if (screens != null) screens.close();
    }

    Desk.State state() {
        if (stage == null) return desk.resting();
        return new Desk.State(true, stage.shows(), picked, stage.running().orElse(null), Set.copyOf(lit), color, pattern,
                screens == null ? Desk.SCREENS.getFirst() : screens.showing());
    }

    boolean knows(String show) {
        return stage != null && stage.shows().stream().anyMatch(s -> s.id().equals(show));
    }

    int screenCount() {
        return screens == null ? 0 : screens.count();
    }

    // ------------------------------------------------------------------ shows

    void pick(String show) {
        if (knows(show)) picked = show;
    }

    /** An empty id plays the chosen show. A look gives way to anything, a running show only to {@link #stop()}. */
    Answer play(String id) {
        String show = id.isEmpty() ? picked : id;
        if (!knows(show)) return Answer.MISSING;
        Stage.Running now = stage.running().orElse(null);
        if (now != null && !desk.looks().containsKey(now.id())) return Answer.BUSY;
        if (now != null || !lit.isEmpty()) stop();
        Instant at = clock.now();
        stage.play(show, desk.looks().containsKey(show) ? at : at.plusMillis(COUNT_IN_MILLIS));
        wasRunning = true;
        return Answer.OK;
    }

    /** Ends everything and gives the stage and the sky back the way they were, wherever the show was. */
    void stop() {
        boolean running = stage != null && stage.running().isPresent();
        if (stage != null) stage.stop();
        if (running) Bukkit.getOnlinePlayers().forEach(Player::resetPlayerTime);
        dark(Desk.SCREENS.getFirst());
    }

    /** Everything off this instant. A running show goes on and lights up again with its next cue. */
    void blackout() {
        dark("off");
    }

    private void dark(String screen) {
        cancelPasses();
        lit.clear();
        if (stage != null) stage.blackout();
        screens(screen);
    }

    // ------------------------------------------------------------------ manual desk

    void press(String id) {
        Desk.Control c = desk.controls().get(id);
        if (c == null || stage == null || passes.containsKey(id)) return;
        if (c.kind() == Desk.Kind.TOGGLE) {
            if (lit.remove(id)) stage.trigger(c.targets(), "all", 0, "off", Map.of(), Bukkit.getOnlinePlayers());
            else {
                lit.add(id);
                send(c, "all", 0);
            }
            return;
        }
        boolean flash = c.kind() == Desk.Kind.FLASH;
        int steps = flash ? FLASHES : Desk.steps(pattern, stage.count(c.targets()));
        int every = flash ? FLASH_EVERY : Math.clamp(PASS / steps, 2, 8);
        String through = pattern;
        // While a pass runs its button is deaf, so hammering it doesn't pile up fire.
        BukkitRunnable pass = new BukkitRunnable() {
            private int step;

            @Override
            public void run() {
                if (step < steps && stage != null) send(c, through, step++);
                else {
                    cancel();
                    passes.remove(id);
                }
            }
        };
        passes.put(id, pass);
        pass.runTaskTimer(plugin, 0, every);
    }

    private void send(Desk.Control c, String through, int step) {
        Collection<? extends Player> viewers = c.kind() == Desk.Kind.FLASH ? flash(Bukkit.getOnlinePlayers()) : Bukkit.getOnlinePlayers();
        if (viewers.isEmpty()) return;
        for (Desk.Step s : c.steps()) {
            Map<String, Object> params = new HashMap<>(s.params());
            if (!params.containsKey("colors")) params.putIfAbsent("color", desk.colors().get(color).color().asHexString());
            stage.trigger(c.targets(), through, step, s.action(), params, viewers);
        }
    }

    void color(String id) {
        if (!desk.colors().containsKey(id)) return;
        color = id;
        if (stage == null) return;
        Map<String, Object> params = Map.of("color", desk.colors().get(id).color().asHexString());
        for (String on : lit) stage.trigger(desk.controls().get(on).targets(), "all", 0, "color", params, Bukkit.getOnlinePlayers());
    }

    void pattern(String name) {
        if (Desk.PATTERNS.contains(name)) pattern = name;
    }

    private void cancelPasses() {
        List.copyOf(passes.values()).forEach(BukkitRunnable::cancel);
        passes.clear();
    }

    // ------------------------------------------------------------------ cues of our own, also used by the desk

    @Override
    public void screens(String show) {
        if (screens != null && Desk.SCREENS.contains(show)) screens.show(show);
    }

    @Override
    public void headline(Collection<? extends Player> to, Words title, Words subtitle, double staySeconds) {
        titles.show(to, title, subtitle, staySeconds);
    }

    /**
     * The one gate every flash goes through, from a show or from the desk, so both together stay under 3 a second too.
     * Players who turned effects off never see one.
     */
    @Override
    public Collection<? extends Player> flash(Collection<? extends Player> to) {
        int now = Bukkit.getCurrentTick();
        if (now != lastFlash && now - lastFlash < FLASH_GAP) return List.of();
        lastFlash = now;
        return to.stream().filter(effects).toList();
    }
}
