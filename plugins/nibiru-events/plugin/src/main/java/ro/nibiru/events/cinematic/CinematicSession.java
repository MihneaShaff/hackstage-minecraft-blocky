package ro.nibiru.events.cinematic;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WeatherType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.ShowPlayback;
import ro.nibiru.events.cinematic.CinematicSpec.Shot;
import ro.nibiru.events.fixture.SimpleFixtureService;
import ro.nibiru.events.util.EventClock;
import ro.nibiru.events.util.Props;
import ro.nibiru.events.util.Text;

/**
 * One viewer watching one cinematic. Each server tick it reads the clock, works out the shot and the time inside
 * it, fires the texts and actions that became due, and moves the camera along the shot's curve. In {@code entity}
 * mode the viewer spectates an invisible {@link ItemDisplay} that only they can see; its teleport interpolation
 * makes the client glide between ticks. In {@code player} mode the viewer is teleported instead (fallback).
 */
final class CinematicSession {

    /** A shot with its camera move resolved to world positions. */
    record Plan(Shot shot, CameraTrack track) {
    }

    private enum State { PREPARING, RUNNING, ENDING }

    private static final double EYE = 1.62;
    private static final long ATTACH_DELAY_MILLIS = 150;
    private static final double CUT_LOOKAHEAD = 0.075;

    final Player viewer;
    final CinematicSpec spec;
    private final NibiruEventsPlugin plugin;
    private final List<Plan> plans;
    private final double[] starts;
    private final Timeline<Object> timeline;
    private final World world;

    private State state = State.PREPARING;
    private ItemDisplay camera;
    private long preparedAt;
    private long startMillis;
    private long lastAttach;
    private int current = -1;
    private boolean cutArmed;
    private boolean skipping;
    private int restoreSmoothingIn;
    private CameraTrack.Pose pose;

    private BossBar chapterBar;
    private BossBar lowerBar;
    private long lowerBarUntil;
    private Component lowerText;
    private long lowerUntil;
    private long lowerSent;
    private boolean timeSet;
    private boolean weatherSet;

    private final List<DancingCrowd> crowds = new ArrayList<>();
    private final List<StageHost> hosts = new ArrayList<>();
    private final List<PointsPopup> popups = new ArrayList<>();
    private final List<ShowPlayback> shows = new ArrayList<>();

    CinematicSession(NibiruEventsPlugin plugin, Player viewer, CinematicSpec spec, List<Plan> plans) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.spec = spec;
        this.plans = List.copyOf(plans);
        this.starts = Timeline.starts(plans.stream().mapToDouble(p -> p.shot().duration()).toArray());
        List<Timeline.Entry<Object>> entries = new ArrayList<>();
        for (int i = 0; i < plans.size(); i++) {
            Shot shot = plans.get(i).shot();
            for (CinematicSpec.Overlay o : shot.texts()) {
                entries.add(new Timeline.Entry<>(starts[i] + o.at(), i, o));
            }
            for (CinematicSpec.Action a : shot.actions()) {
                entries.add(new Timeline.Entry<>(starts[i] + a.at(), i, a));
            }
        }
        this.timeline = new Timeline<>(entries);
        this.world = viewer.getWorld();
    }

    // ------------------------------------------------------------------ resolving anchors

    /**
     * Turns the shots' anchors into world positions. Throws with every missing anchor named by shot, so an author
     * sees all problems at once.
     */
    static List<Plan> resolve(List<Shot> shots, Function<String, Optional<Location>> anchors) {
        List<String> missing = new ArrayList<>();
        World world = null;
        for (Shot shot : shots) {
            for (CinematicSpec.Key key : shot.keys()) {
                for (String id : key.lookAt() == null ? List.of(key.anchor()) : List.of(key.anchor(), key.lookAt())) {
                    Optional<Location> at = anchors.apply(id);
                    if (at.isEmpty()) {
                        String note = shot.label() + ": ancora '" + id + "'";
                        if (!missing.contains(note)) missing.add(note);
                    } else if (world == null) {
                        world = at.get().getWorld();
                    } else if (at.get().getWorld() != world) {
                        throw new IllegalArgumentException(shot.label() + ": ancora '" + id
                                + "' e in alta lume; toata camera trebuie sa fie intr-o singura lume");
                    }
                }
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("ancore lipsa (zones.yml): " + String.join(", ", missing));
        }
        List<Plan> plans = new ArrayList<>();
        CameraTrack.Pose previous = null;
        for (Shot shot : shots) {
            List<CameraTrack.Key> keys = new ArrayList<>();
            boolean tracking = shot.keys().stream().allMatch(k -> k.lookAt() != null);
            if (shot.glide() && previous != null) {
                double yaw = Math.toRadians(previous.yaw());
                double pitch = Math.toRadians(previous.pitch());
                double[] look = tracking ? new double[]{previous.x() - Math.sin(yaw) * Math.cos(pitch) * 20,
                        previous.y() - Math.sin(pitch) * 20, previous.z() + Math.cos(yaw) * Math.cos(pitch) * 20} : null;
                keys.add(new CameraTrack.Key(0, previous.x(), previous.y(), previous.z(), previous.yaw(), previous.pitch(), look));
            }
            for (CinematicSpec.Key key : shot.keys()) {
                Location anchor = anchors.apply(key.anchor()).orElseThrow();
                Location at = SimpleFixtureService.offset(anchor, key.offset());
                double[] look = null;
                if (key.lookAt() != null) {
                    Location target = SimpleFixtureService.offset(anchors.apply(key.lookAt()).orElseThrow(), key.lookOffset());
                    look = new double[]{target.getX(), target.getY(), target.getZ()};
                }
                keys.add(new CameraTrack.Key(key.at(), at.getX(), at.getY(), at.getZ(), anchor.getYaw() + key.yaw(),
                        key.pitch(), look));
            }
            CameraTrack track = new CameraTrack(keys, shot.duration(), shot.easing());
            plans.add(new Plan(shot, track));
            previous = track.end();
        }
        return plans;
    }

    // ------------------------------------------------------------------ start

    /** Puts the viewer in spectator, at the first pose, with the camera entity next to them. */
    void begin(long now) {
        CameraTrack.Pose first = plans.getFirst().track().start();
        Location start = location(first);
        viewer.setGameMode(org.bukkit.GameMode.SPECTATOR);
        if (spec.camera() == CinematicSpec.CameraMode.PLAYER) {
            viewer.teleport(start.clone().subtract(0, EYE, 0));
            state = State.RUNNING;
            startMillis = now;
            return;
        }
        viewer.teleport(start.clone().subtract(0, EYE, 0));
        camera = start.getWorld().spawn(start, ItemDisplay.class, d -> {
            d.setVisibleByDefault(false);
            d.setTeleportDuration(spec.smoothing());
            d.setPersistent(false);
            Props.tag(d, Actors.OWNER);
        });
        viewer.showEntity(plugin, camera);
        preparedAt = now;
    }

    boolean isCamera(org.bukkit.entity.Entity entity) {
        return camera != null && camera.equals(entity);
    }

    boolean ending() {
        return state == State.ENDING;
    }

    /** The viewer pressed SHIFT; the service ends the session on the next tick. Don't grab the camera back. */
    void skip() {
        skipping = true;
    }

    /** One server tick. Returns false when the cinematic is over. */
    boolean tick(long now) {
        if (state == State.ENDING) {
            return false;
        }
        if (state == State.PREPARING) {
            // The client must know the camera entity before it can look through it.
            if (now - preparedAt >= ATTACH_DELAY_MILLIS) {
                attach(now);
                state = State.RUNNING;
                startMillis = now;
            } else {
                return true;
            }
        }
        double elapsed = (now - startMillis) / 1000.0;
        int shot = Timeline.shotAt(starts, elapsed);
        if (shot < 0) {
            return false;
        }
        if (shot != current) {
            enter(shot);
        }
        for (Timeline.Entry<Object> entry : timeline.due(elapsed)) {
            try {
                run(entry, now);
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Cinematic " + spec.id() + ", " + plans.get(entry.shot()).shot().label()
                        + ": " + e.getMessage());
            }
        }
        move(plans.get(shot).track().at(elapsed - starts[shot]));
        if (camera != null && !cutArmed && shot + 1 < plans.size() && !plans.get(shot + 1).shot().glide()
                && elapsed + CUT_LOOKAHEAD >= starts[shot + 1]) {
            camera.setTeleportDuration(0); // the next teleport is a cut: no glide between the two shots
            cutArmed = true;
        }
        if (camera != null && !skipping && !camera.equals(viewer.getSpectatorTarget()) && now - lastAttach > 1000) {
            attach(now); // the client dropped the camera (lag, chunk change): look through it again
        }
        crowds.forEach(c -> c.tick(now));
        hosts.forEach(h -> h.tick(now));
        popups.removeIf(p -> p.tick(viewer, pose, now));
        overlays(now, elapsed);
        return true;
    }

    private void attach(long now) {
        lastAttach = now;
        if (camera != null && camera.isValid() && viewer.isOnline()) {
            viewer.setSpectatorTarget(camera);
        }
    }

    private void enter(int shot) {
        boolean cut = current >= 0 && !plans.get(shot).shot().glide();
        current = shot;
        for (DancingCrowd c : List.copyOf(crowds)) {
            if (shot > c.lastShot) {
                c.remove();
                crowds.remove(c);
            }
        }
        for (StageHost h : List.copyOf(hosts)) {
            if (shot > h.lastShot) {
                h.remove();
                hosts.remove(h);
            }
        }
        if (camera != null && cut) {
            if (cutArmed) {
                restoreSmoothingIn = 1;
            } else {
                camera.setTeleportDuration(0);
                restoreSmoothingIn = 2;
            }
            cutArmed = false;
        }
        String chapter = plans.get(shot).shot().chapter();
        if (chapter != null) {
            if (chapter.isBlank()) {
                if (chapterBar != null) viewer.hideBossBar(chapterBar);
                chapterBar = null;
            } else if (chapterBar == null) {
                chapterBar = BossBar.bossBar(Text.mm(chapter, viewer), 0f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
                viewer.showBossBar(chapterBar);
            } else {
                chapterBar.name(Text.mm(chapter, viewer));
            }
        }
    }

    private void move(CameraTrack.Pose p) {
        pose = p;
        Location at = location(p);
        if (camera != null) {
            camera.teleport(at);
            if (restoreSmoothingIn > 0 && --restoreSmoothingIn == 0) {
                camera.setTeleportDuration(spec.smoothing());
            }
        } else if (viewer.isOnline()) {
            viewer.teleport(at.subtract(0, EYE, 0));
        }
    }

    private Location location(CameraTrack.Pose p) {
        return new Location(world, p.x(), p.y(), p.z(), p.yaw(), p.pitch());
    }

    // ------------------------------------------------------------------ texts

    private void overlays(long now, double elapsed) {
        if (lowerText != null) {
            if (now >= lowerUntil) {
                viewer.sendActionBar(Component.empty());
                lowerText = null;
            } else if (now - lowerSent >= 1000) {
                viewer.sendActionBar(lowerText);
                lowerSent = now;
            }
        }
        if (lowerBar != null && now >= lowerBarUntil) {
            viewer.hideBossBar(lowerBar);
            lowerBar = null;
        }
        if (chapterBar != null) {
            chapterBar.progress((float) Math.max(0, Math.min(1, elapsed / starts[starts.length - 1])));
        }
    }

    private void run(Timeline.Entry<Object> entry, long now) {
        switch (entry.item()) {
            case CinematicSpec.Title t -> viewer.showTitle(Title.title(Text.mm(t.title(), viewer), Text.mm(t.subtitle(), viewer),
                    Title.Times.times(millis(t.fadeIn()), millis(t.stay()), millis(t.fadeOut()))));
            case CinematicSpec.Lower l when l.bossbar() -> {
                if (lowerBar != null) viewer.hideBossBar(lowerBar);
                BossBar.Color color = BossBar.Color.NAMES.value(l.color().toLowerCase(java.util.Locale.ROOT));
                lowerBar = BossBar.bossBar(Text.mm(l.text(), viewer), 1f, color == null ? BossBar.Color.WHITE : color,
                        BossBar.Overlay.PROGRESS);
                viewer.showBossBar(lowerBar);
                lowerBarUntil = now + (long) (l.seconds() * 1000);
            }
            case CinematicSpec.Lower l -> {
                lowerText = Text.mm(l.text(), viewer);
                lowerUntil = now + (long) (l.seconds() * 1000);
                lowerSent = 0;
            }
            case CinematicSpec.Action a -> action(a, entry.shot(), now);
            default -> {
            }
        }
    }

    private static Duration millis(double seconds) {
        return Duration.ofMillis((long) (seconds * 1000));
    }

    // ------------------------------------------------------------------ actions

    private void action(CinematicSpec.Action action, int shot, long now) {
        switch (action) {
            case CinematicSpec.PlayShow a -> {
                if (plugin.shows().get(a.show()).isEmpty()) {
                    throw new IllegalArgumentException("show necunoscut '" + a.show() + "'");
                }
                var audience = audience(a.audience());
                timeSet = true; // shows may set the viewer's time; a stopped show never runs its reset cue
                shows.add(a.loop() ? plugin.shows().playDemo(a.show(), audience::get, true)
                        : plugin.shows().play(a.show(), audience::get, EventClock.now()));
            }
            case CinematicSpec.StopShow a -> {
                for (ShowPlayback playback : List.copyOf(shows)) {
                    if (a.show().equals("all") || playback.show().id().equals(a.show())) {
                        playback.stop();
                        shows.remove(playback);
                    }
                }
            }
            case CinematicSpec.Fixture a -> {
                double bpm = beat(0)[1];
                plugin.fixtures().trigger(a.targets(), a.pattern(), new FixtureAction(a.action(), a.params(),
                        audience(a.audience()).get(), 60_000.0 / bpm, 0));
            }
            case CinematicSpec.Preset a -> plugin.fixtures().presets().play(plugin.fixtures(), a.name(),
                    audience(a.audience()).get(), 60_000.0 / beat(0)[1], 0, 0);
            case CinematicSpec.Points a -> {
                Location fixed = a.anchor() == null ? null
                        : plugin.zones().anchor(a.anchor()).map(l -> SimpleFixtureService.offset(l, a.offset())).orElse(null);
                popups.add(new PointsPopup(plugin, viewer, a, fixed, pose, camera == null ? 1 : spec.smoothing(), now));
            }
            case CinematicSpec.Crowd a -> {
                Location anchor = anchor(a.anchor());
                double[] beat = beat(a.bpm());
                crowds.add(new DancingCrowd(plugin, plugin.getLogger(), a, anchor, face(a.face()), shot, List.of(viewer),
                        beat[1], (long) beat[0]));
            }
            case CinematicSpec.Host a -> {
                Location anchor = anchor(a.anchor());
                double[] beat = beat(0);
                hosts.add(new StageHost(plugin, plugin.getLogger(), a, anchor, face(a.face()), shot, List.of(viewer),
                        beat[1], (long) beat[0], now));
            }
            case CinematicSpec.Drop a -> {
                hosts.forEach(h -> h.drop(a.line(), now));
                crowds.forEach(DancingCrowd::hype);
            }
            case CinematicSpec.Sound a -> viewer.playSound(Sound.sound(Key.key(a.sound()), Sound.Source.MASTER, a.volume(),
                    a.pitch()), Sound.Emitter.self());
            case CinematicSpec.Time a -> {
                viewer.setPlayerTime(a.ticks(), false);
                timeSet = true;
            }
            case CinematicSpec.Weather a -> {
                viewer.setPlayerWeather(a.clear() ? WeatherType.CLEAR : WeatherType.DOWNFALL);
                weatherSet = true;
            }
        }
    }

    private java.util.function.Supplier<Collection<? extends Player>> audience(String audience) {
        return switch (audience) {
            case "world" -> () -> viewer.getWorld().getPlayers();
            case "all" -> Bukkit::getOnlinePlayers;
            default -> () -> viewer.isOnline() ? List.of(viewer) : List.of();
        };
    }

    private Location anchor(String id) {
        return plugin.zones().anchor(id).orElseThrow(() -> new IllegalArgumentException("ancora lipsa '" + id + "'"));
    }

    /** Where a crowd or host looks: an anchor at head height, or null for the anchor's own facing. */
    private Location face(String id) {
        return id == null ? null : anchor(id).add(0, 1.6, 0);
    }

    /**
     * {origin millis, bpm} of the beat the dancers follow: the given BPM, else the music of a show this cinematic
     * started, else the file's {@code bpm}, else 120. Without a show, beat 0 is the start of the cinematic.
     */
    private double[] beat(double wanted) {
        if (wanted > 0) {
            return new double[]{startMillis, wanted};
        }
        for (ShowPlayback playback : shows) {
            if (!playback.isRunning() || playback.show().trackId() == null) {
                continue;
            }
            var track = plugin.music().track(playback.show().trackId());
            if (track.isPresent()) {
                double musicMs = 0;
                for (Cue cue : playback.show().cues()) {
                    if (cue.type().equals("sound") && cue.params().containsKey("_music_ms")) {
                        musicMs = cue.number("_music_ms", 0);
                        break;
                    }
                }
                return new double[]{playback.startsAt().toEpochMilli() + musicMs + track.get().grid().offsetMillis(),
                        track.get().grid().bpm()};
            }
        }
        return new double[]{startMillis, spec.bpm() > 0 ? spec.bpm() : 120};
    }

    // ------------------------------------------------------------------ end

    /** Removes everything this session put in the world or on the screen. Does not restore the player. */
    void cleanup(boolean completed) {
        state = State.ENDING;
        crowds.forEach(DancingCrowd::remove);
        crowds.clear();
        hosts.forEach(StageHost::remove);
        hosts.clear();
        popups.forEach(PointsPopup::remove);
        popups.clear();
        if (spec.stopShows()) {
            shows.forEach(ShowPlayback::stop);
        }
        shows.clear();
        if (viewer.isOnline()) {
            if (chapterBar != null) viewer.hideBossBar(chapterBar);
            if (lowerBar != null) viewer.hideBossBar(lowerBar);
            if (lowerText != null) viewer.sendActionBar(Component.empty());
            if (timeSet) viewer.resetPlayerTime();
            if (weatherSet) viewer.resetPlayerWeather();
            if (!completed) viewer.clearTitle();
            if (camera != null && viewer.getSpectatorTarget() != null) {
                viewer.setSpectatorTarget(null);
            }
        }
        chapterBar = null;
        lowerBar = null;
        if (camera != null) {
            camera.remove();
        }
    }
}
