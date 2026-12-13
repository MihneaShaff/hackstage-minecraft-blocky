package ro.nibiru.events.event;

import java.io.File;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.events.api.analytics.AnalyticsService;
import ro.nibiru.events.api.brand.BrandService;
import ro.nibiru.events.api.campaign.CampaignService;
import ro.nibiru.events.api.campaign.ObjectiveType;
import ro.nibiru.events.api.event.EventRun;
import ro.nibiru.events.api.event.EventService;
import ro.nibiru.events.api.event.EventState;
import ro.nibiru.events.api.event.EventStateChangeEvent;
import ro.nibiru.events.api.event.EventType;
import ro.nibiru.events.api.event.NibiruEvent;
import ro.nibiru.events.api.show.ShowPlayback;
import ro.nibiru.events.api.zone.ZoneService;
import ro.nibiru.events.show.SimpleShowService;
import ro.nibiru.events.util.Durations;
import ro.nibiru.events.util.Text;
import ro.nibiru.events.util.EventClock;

/**
 * Programul de evenimente din {@code events.yml}.
 *
 * <p>In fiecare tick se calculeaza starea fiecarei rulari din ceas si se reactioneaza la schimbari:
 * <ul>
 *   <li>WARMUP: anunt in chat, bossbar cu countdown in zona evenimentului, show-ul e "armat"</li>
 *   <li>LIVE: show-ul porneste exact la {@code startsAt}; jucatorii din zona primesc prezenta</li>
 *   <li>ENDED / CANCELLED: curatenie + analytics</li>
 * </ul>
 */
public final class SimpleEventService implements EventService {

    private static final int ATTENDANCE_EVERY_TICKS = 100;

    private final Plugin plugin;
    private final Logger logger;
    private final SimpleShowService shows;
    private final ZoneService zones;
    private final BrandService brands;
    private final CampaignService campaigns;
    private final AnalyticsService analytics;

    private final Map<String, NibiruEvent> events = new LinkedHashMap<>();
    private final Map<String, EventState> lastState = new HashMap<>();
    private final Set<String> cancelled = new HashSet<>();
    private final Map<String, ShowPlayback> playbacks = new HashMap<>();
    private final Map<String, Countdown> countdowns = new HashMap<>();
    private final Map<String, Set<UUID>> attendees = new HashMap<>();

    private boolean announceWarmup = true;
    private BukkitTask task;
    private long tickCounter;

    public SimpleEventService(Plugin plugin, SimpleShowService shows, ZoneService zones, BrandService brands,
                              CampaignService campaigns, AnalyticsService analytics) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.shows = shows;
        this.zones = zones;
        this.brands = brands;
        this.campaigns = campaigns;
        this.analytics = analytics;
    }

    /** Empty for rehearsals started directly through the show service. */
    public Optional<String> venueOf(ShowPlayback playback) {
        if (!playbacks.containsValue(playback)) return Optional.empty();
        for (var event : events.values()) {
            for (var run : event.runs()) {
                if (playbacks.get(key(event.id(), run.runId())) == playback)
                    return Optional.of(event.venueZoneId());
            }
        }
        return Optional.empty();
    }

    public void setAnnounceWarmup(boolean announceWarmup) {
        this.announceWarmup = announceWarmup;
    }

    // ------------------------------------------------------------------ incarcare

    public void load(File file, ZoneId zone) {
        events.clear();
        ConfigurationSection root = YamlConfiguration.loadConfiguration(file).getConfigurationSection("events");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(id);
                if (section == null) {
                    continue;
                }
                try {
                    register(parse(id, section, zone));
                } catch (RuntimeException e) {
                    logger.severe("Evenimentul '" + id + "' nu s-a putut incarca: " + e.getMessage());
                }
            }
        }
        logger.info("Evenimente incarcate: " + events.size());
    }

    private static NibiruEvent parse(String id, ConfigurationSection section, ZoneId zone) {
        List<EventRun> runs = new ArrayList<>();
        for (Map<?, ?> raw : section.getMapList("runs")) {
            Object start = raw.get("start");
            if (start == null) {
                throw new IllegalArgumentException("o rulare nu are 'start'");
            }
            String runId = raw.containsKey("id") ? String.valueOf(raw.get("id")) : "run-" + (runs.size() + 1);
            runs.add(new EventRun(runId, Durations.toInstant(String.valueOf(start), zone)));
        }
        return new NibiruEvent(
                id,
                section.getString("name", id),
                EventType.valueOf(section.getString("type", "CONCERT").toUpperCase()),
                requireString(section, "show"),
                requireString(section, "venue"),
                Optional.ofNullable(section.getString("brand")),
                Durations.toDuration(section.getString("warmup", "5m")),
                runs);
    }

    private static String requireString(ConfigurationSection section, String key) {
        String value = section.getString(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("lipseste '" + key + "'");
        }
        return value;
    }

    public void start() {
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 1L);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
        }
        countdowns.values().forEach(Countdown::hideAll);
        countdowns.clear();
        playbacks.values().forEach(ShowPlayback::stop);
        playbacks.clear();
    }

    // ------------------------------------------------------------------ bucla principala

    private void tick() {
        tickCounter++;
        Instant now = EventClock.now();
        for (NibiruEvent event : List.copyOf(events.values())) {
            for (EventRun run : event.runs()) {
                String key = key(event.id(), run.runId());
                EventState state = compute(event, run, now);
                EventState previous = lastState.put(key, state);

                if (previous == null) {
                    // Prima evaluare (pornire server / reload): reactionam doar daca rularea e in desfasurare.
                    if (state.isActive()) {
                        transition(event, run, EventState.SCHEDULED, state);
                    }
                } else if (previous != state) {
                    transition(event, run, previous, state);
                }

                if (state == EventState.WARMUP && tickCounter % 20 == 0) {
                    updateCountdown(event, run, now);
                }
                if (state == EventState.LIVE && tickCounter % ATTENDANCE_EVERY_TICKS == 0) {
                    markAttendance(event, run);
                }
            }
        }
    }

    private EventState compute(NibiruEvent event, EventRun run, Instant now) {
        if (cancelled.contains(key(event.id(), run.runId()))) {
            return EventState.CANCELLED;
        }
        Instant start = run.startsAt();
        if (now.isBefore(start.minus(event.warmup()))) {
            return EventState.SCHEDULED;
        }
        if (now.isBefore(start)) {
            return EventState.WARMUP;
        }
        ShowPlayback current = playbacks.get(key(event.id(), run.runId()));
        if (current != null && current.show().loop()) {
            return current.isRunning() ? EventState.LIVE : EventState.ENDED;
        }
        if (lastState.get(key(event.id(), run.runId())) == EventState.ENDED
                && shows.get(event.showId()).map(show -> show.loop()).orElse(false)) return EventState.ENDED;
        if (now.isBefore(start.plus(showDuration(event)))) {
            return EventState.LIVE;
        }
        return EventState.ENDED;
    }

    private Duration showDuration(NibiruEvent event) {
        return shows.get(event.showId())
                .map(show -> Durations.ticks(show.durationTicks()))
                .orElse(Duration.ZERO);
    }

    private void transition(NibiruEvent event, EventRun run, EventState from, EventState to) {
        String key = key(event.id(), run.runId());
        logger.info("Eveniment " + key + ": " + from + " -> " + to);
        analytics.track("eveniment.stare", Map.of("eveniment", event.id(), "rulare", run.runId(), "stare", to.name()));
        Bukkit.getPluginManager().callEvent(new EventStateChangeEvent(event, run, from, to));

        switch (to) {
            case WARMUP -> {
                armShow(event, run);
                countdowns.put(key, new Countdown());
                updateCountdown(event, run, EventClock.now());
                if (announceWarmup) {
                    Bukkit.broadcast(Text.prefixed(event.displayName() + " <gray>incepe in curand. Vino la</gray> <white>"
                            + zones.get(event.venueZoneId()).map(z -> z.name()).orElse(event.venueZoneId()) + "</white><gray>!</gray>"));
                }
            }
            case LIVE -> {
                removeCountdown(key);
                armShow(event, run);
                markAttendance(event, run);
            }
            case ENDED, CANCELLED -> {
                removeCountdown(key);
                ShowPlayback playback = playbacks.remove(key);
                if (playback != null && (to == EventState.CANCELLED || playback.show().loop())) {
                    playback.stop();
                }
                Set<UUID> present = attendees.remove(key);
                analytics.track("eveniment.final", Map.of(
                        "eveniment", event.id(), "rulare", run.runId(), "stare", to.name(),
                        "prezenta", present == null ? 0 : present.size()));
            }
            default -> {
                // SCHEDULED: nimic de facut
            }
        }
    }

    /** Porneste (armeaza) show-ul legat de ceasul rularii, daca nu e deja pornit. */
    private void armShow(NibiruEvent event, EventRun run) {
        String key = key(event.id(), run.runId());
        if (playbacks.containsKey(key)) {
            return;
        }
        if (shows.get(event.showId()).isEmpty()) {
            logger.warning("Evenimentul " + event.id() + " foloseste show-ul inexistent '" + event.showId() + "'");
            return;
        }
        String venue = event.venueZoneId();
        playbacks.put(key, shows.play(event.showId(), () -> zones.playersIn(venue), run.startsAt()));
    }

    private void markAttendance(NibiruEvent event, EventRun run) {
        Set<UUID> present = attendees.computeIfAbsent(key(event.id(), run.runId()), k -> new HashSet<>());
        for (Player player : List.copyOf(zones.playersIn(event.venueZoneId()))) {
            if (present.add(player.getUniqueId())) {
                analytics.track("eveniment.prezenta", player.getUniqueId(), Map.of(
                        "eveniment", event.id(), "rulare", run.runId()));
                campaigns.progress(player, ObjectiveType.ATTEND_EVENT, event.id());
            }
        }
    }

    // ------------------------------------------------------------------ countdown (bossbar)

    private void updateCountdown(NibiruEvent event, EventRun run, Instant now) {
        Countdown countdown = countdowns.get(key(event.id(), run.runId()));
        if (countdown == null) {
            return;
        }
        long remaining = Math.max(0, Duration.between(now, run.startsAt()).toSeconds());
        long total = Math.max(1, event.warmup().toSeconds());
        String sponsor = event.brandId()
                .flatMap(brands::get)
                .map(brand -> " <gray>prezentat de</gray> <color:" + brand.color() + ">" + brand.name() + "</color>")
                .orElse("");
        countdown.bar.name(Text.mm(event.displayName() + sponsor + " <gray>»</gray> <white>" + Durations.clock(remaining)));
        countdown.bar.progress(Math.clamp((float) remaining / total, 0f, 1f));
        countdown.showTo(zones.playersIn(event.venueZoneId()));
    }

    private void removeCountdown(String key) {
        Countdown countdown = countdowns.remove(key);
        if (countdown != null) {
            countdown.hideAll();
        }
    }

    /** Bossbar-ul de countdown, afisat doar celor din zona evenimentului. */
    private static final class Countdown {
        private final BossBar bar = BossBar.bossBar(Text.mm(""), 1f, BossBar.Color.PINK, BossBar.Overlay.NOTCHED_20);
        private final Set<UUID> viewers = new HashSet<>();

        void showTo(Collection<? extends Player> players) {
            Set<UUID> now = new HashSet<>();
            for (Player player : players) {
                now.add(player.getUniqueId());
                if (viewers.add(player.getUniqueId())) {
                    ro.nibiru.events.points.PointsHud.show(player, bar);
                }
            }
            for (UUID uuid : List.copyOf(viewers)) {
                if (!now.contains(uuid)) {
                    viewers.remove(uuid);
                    Player player = Bukkit.getPlayer(uuid);
                    if (player != null) {
                        ro.nibiru.events.points.PointsHud.hide(player, bar);
                    }
                }
            }
        }

        void hideAll() {
            for (UUID uuid : viewers) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null) {
                    ro.nibiru.events.points.PointsHud.hide(player, bar);
                }
            }
            viewers.clear();
        }
    }

    // ------------------------------------------------------------------ API

    @Override
    public Collection<NibiruEvent> all() {
        return Collections.unmodifiableCollection(events.values());
    }

    @Override
    public Optional<NibiruEvent> get(String eventId) {
        return Optional.ofNullable(events.get(eventId));
    }

    @Override
    public void register(NibiruEvent event) {
        events.put(event.id(), event);
    }

    @Override
    public EventState stateOf(String eventId, String runId) {
        NibiruEvent event = events.get(eventId);
        if (event == null) {
            throw new IllegalArgumentException("Eveniment necunoscut: " + eventId);
        }
        EventRun run = event.runs().stream().filter(r -> r.runId().equals(runId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Rulare necunoscuta: " + runId));
        return compute(event, run, EventClock.now());
    }

    @Override
    public EventRun scheduleRun(String eventId, Instant startsAt) {
        NibiruEvent event = events.get(eventId);
        if (event == null) {
            throw new IllegalArgumentException("Eveniment necunoscut: " + eventId);
        }
        EventRun run = new EventRun("manual-" + startsAt.getEpochSecond(), startsAt);
        List<EventRun> runs = new ArrayList<>(event.runs());
        runs.add(run);
        register(new NibiruEvent(event.id(), event.displayName(), event.type(), event.showId(),
                event.venueZoneId(), event.brandId(), event.warmup(), runs));
        return run;
    }

    @Override
    public void cancelRun(String eventId, String runId) {
        cancelled.add(key(eventId, runId));
    }

    private static String key(String eventId, String runId) {
        return eventId + "/" + runId;
    }
}
