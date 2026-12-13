package ro.nibiru.events.show;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.SoundStop;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.api.analytics.AnalyticsService;
import ro.nibiru.events.api.music.MusicService;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.CueHandler;
import ro.nibiru.events.api.show.Show;
import ro.nibiru.events.api.show.ShowAudience;
import ro.nibiru.events.api.show.ShowPlayback;
import ro.nibiru.events.api.show.ShowService;
import ro.nibiru.events.api.zone.ZoneService;
import ro.nibiru.events.util.EventClock;

/** Incarca show-urile din {@code shows/*.yml} si le ruleaza, tick cu tick. */
public final class SimpleShowService implements ShowService {

    private final Plugin plugin;
    private final Logger logger;
    private final ZoneService zones;
    private final AnalyticsService analytics;

    private final Map<String, Show> shows = new LinkedHashMap<>();
    private final Map<String, CueHandler> handlers = new LinkedHashMap<>();
    private final List<ActivePlayback> active = new ArrayList<>();
    private final Set<String> warnedTypes = new HashSet<>();

    private final List<Consumer<ShowPlayback>> finishListeners = new ArrayList<>();

    private int catchUpTicks = 40;
    private MusicService music;
    private BukkitTask task;

    public SimpleShowService(Plugin plugin, ZoneService zones, AnalyticsService analytics) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.zones = zones;
        this.analytics = analytics;
    }

    /** Piesele pe care se pot sincroniza show-urile (sectiunea {@code music:} din show). */
    public void setMusic(MusicService music) {
        this.music = music;
    }

    /** Apelat cand un show se termina sau e oprit (ex. blackout pentru echipamentele de scena). */
    public void addFinishListener(Consumer<ShowPlayback> listener) {
        finishListeners.add(listener);
    }

    public void setCatchUpTicks(int catchUpTicks) {
        this.catchUpTicks = Math.max(0, catchUpTicks);
    }

    /** Incarca toate fisierele .yml din folder (si subfoldere). Un show stricat nu le strica pe celelalte. */
    public void loadDirectory(File directory) {
        List.copyOf(active).forEach(ShowPlayback::stop);
        shows.clear();
        if (!directory.isDirectory()) {
            return;
        }
        try (Stream<Path> files = Files.walk(directory.toPath())) {
            files.filter(path -> path.toString().endsWith(".yml") || path.toString().endsWith(".yaml"))
                    .sorted()
                    .forEach(path -> {
                        try {
                            Show show = music == null ? ShowLoader.load(path.toFile()) : ShowLoader.load(path.toFile(), music::track);
                            register(show);
                        } catch (RuntimeException e) {
                            logger.log(Level.SEVERE, "Show-ul din " + path.getFileName() + " nu s-a putut incarca: " + e.getMessage());
                        }
                    });
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Nu am putut citi folderul de show-uri", e);
        }
        logger.info("Show-uri incarcate: " + shows.size());
    }

    public void start() {
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
        }
        new ArrayList<>(active).forEach(ShowPlayback::stop);
    }

    private void tick() {
        if (active.isEmpty()) {
            return;
        }
        Instant now = EventClock.now();
        for (ActivePlayback playback : new ArrayList<>(active)) {
            playback.tick(now);
        }
    }

    void runCue(ActivePlayback playback, Cue cue) {
        CueHandler handler = handlers.get(cue.type());
        if (handler == null) {
            if (warnedTypes.add(cue.type())) {
                logger.warning("Tip de cue necunoscut: '" + cue.type() + "' (show " + playback.show().id()
                        + "). Tipuri disponibile: " + handlers.keySet());
            }
            return;
        }
        try {
            handler.handle(cue, playback);
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, "Cue-ul '" + cue.type() + "' la tick " + cue.atTick()
                    + " din show-ul " + playback.show().id() + " a esuat: " + e.getMessage(), e);
        }
    }

    void stopTrack(ActivePlayback playback) {
        // Piesa show-ului se opreste odata cu el (important la "/ne show stop" in mijlocul piesei).
        playback.show().track().flatMap(id -> music == null ? java.util.Optional.empty() : music.track(id)).ifPresent(track -> {
            SoundStop stop = SoundStop.named(Key.key(track.sound()));
            playback.audience().players().forEach(player -> player.stopSound(stop));
        });
    }

    void onFinished(ActivePlayback playback) {
        active.remove(playback);
        stopTrack(playback);
        // A show that set the sky ("time" cue) gives it back, also when /ne show stop cut it before its own reset cue.
        if (playback.show().cues().stream().anyMatch(cue -> cue.type().equals("time"))) {
            playback.audience().players().forEach(org.bukkit.entity.Player::resetPlayerTime);
        }
        for (Consumer<ShowPlayback> listener : finishListeners) {
            try {
                listener.accept(playback);
            } catch (RuntimeException e) {
                logger.log(Level.WARNING, "Listener de final de show a esuat", e);
            }
        }
        if (playback.skipped() > 0) {
            logger.info("Show-ul " + playback.show().id() + " s-a terminat; " + playback.skipped()
                    + " cue-uri au fost sarite (intarziere peste limita).");
        }
        analytics.track("show.final", Map.of("show", playback.show().id(), "sarite", playback.skipped()));
    }

    ZoneService zones() {
        return zones;
    }

    // ------------------------------------------------------------------ API

    @Override
    public Collection<Show> all() {
        return Collections.unmodifiableCollection(shows.values());
    }

    @Override
    public Optional<Show> get(String showId) {
        return Optional.ofNullable(shows.get(showId));
    }

    @Override
    public void register(Show show) {
        shows.put(show.id(), show);
    }

    @Override
    public ShowPlayback play(String showId, ShowAudience audience, Instant startsAt) {
        Show show = get(showId).orElseThrow(() -> new IllegalArgumentException("Show necunoscut: " + showId));
        return start(show, audience, startsAt);
    }

    /** Per-rehearsal loop override. Do not change the registered show or scheduled performances. */
    public ShowPlayback playDemo(String id, ShowAudience audience, boolean loop) {
        var source = get(id).orElseThrow();
        return start(new Show(id, source.name(), source.durationTicks(), source.cues(), source.trackId(), loop),
                audience, EventClock.now());
    }

    /** A show adapted for one performance (other fixtures, other speakers), without registering it. */
    public ShowPlayback play(Show show, ShowAudience audience, Instant startsAt) {
        return start(show, audience, startsAt);
    }

    private ShowPlayback start(Show show, ShowAudience audience, Instant startsAt) {
        String showId = show.id();
        ActivePlayback playback = new ActivePlayback(this, show, audience, startsAt, catchUpTicks);
        active.add(playback);
        analytics.track("show.pornit", Map.of("show", showId, "start", startsAt.toString()));
        return playback;
    }

    @Override
    public Collection<ShowPlayback> active() {
        return List.copyOf(active);
    }

    @Override
    public void registerCueHandler(String type, CueHandler handler) {
        handlers.put(type, handler);
    }

    public Set<String> cueTypes() {
        return Collections.unmodifiableSet(handlers.keySet());
    }
}
