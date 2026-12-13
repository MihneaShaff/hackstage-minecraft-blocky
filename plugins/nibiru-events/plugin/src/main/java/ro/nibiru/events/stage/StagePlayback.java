package ro.nibiru.events.stage;

import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import ro.nibiru.events.NibiruEventsPlugin;
import ro.nibiru.events.api.music.Track;
import ro.nibiru.events.api.show.ShowPlayback;
import ro.nibiru.events.util.Durations;
import ro.nibiru.events.util.EventClock;

public final class StagePlayback {
    private static final String DEMO = "main-stage-demo";
    private final NibiruEventsPlugin plugin;

    public StagePlayback(NibiruEventsPlugin plugin) {
        this.plugin = plugin;
    }

    Optional<ShowPlayback> current(boolean musicOnly) {
        return plugin.shows().active().stream().filter(p -> p.isRunning() && p.currentTick() >= 0)
                .filter(p -> !musicOnly || p.show().track().isPresent())
                .filter(p -> !plugin.programme().elsewhere(p))
                .filter(p -> plugin.events().venueOf(p).orElse("mainstage").equals("mainstage"))
                .max(Comparator.comparing(ShowPlayback::startsAt));
    }

    public Optional<Track> track(ShowPlayback p) {
        return p.show().track().flatMap(plugin.music()::track);
    }

    public boolean betweenSets() { return current(false).isEmpty(); }

    public String nowPlaying() {
        return current(false).map(p -> track(p).map(t -> plugin.music().artist(t.id()).orElse(p.show().name())
                + "\n" + t.name()).orElse(p.show().name())).orElse("ARENA A");
    }

    public Optional<Map.Entry<String, Instant>> next() {
        Instant now = EventClock.now();
        var act = plugin.programme().next(ro.nibiru.events.programme.ProgrammeService.MAIN);
        return java.util.stream.Stream.concat(act.stream(), plugin.events().all().stream().filter(e -> "mainstage".equals(e.venueZoneId()))
                .flatMap(e -> e.runs().stream().filter(run -> run.startsAt().isAfter(now)
                        && plugin.events().stateOf(e.id(), run.runId()) != ro.nibiru.events.api.event.EventState.CANCELLED)
                        .map(run -> Map.entry(e.displayName().replaceAll("<[^>]*>", ""), run.startsAt()))))
                .min(Map.Entry.comparingByValue());
    }

    public String status() {
        return current(false).map(p -> {
            int tick = p.currentTick();
            var cues = p.show().cues();
            var next = cues.stream().filter(c -> c.atTick() > tick)
                    .filter(c -> !c.string("sound").orElse("").equals("minecraft:block.note_block.hat")).findFirst();
            if (next.isEmpty() && p.show().loop()) next = cues.stream().findFirst();
            return p.show().name() + " / " + track(p).map(t -> t.name() + " / " + t.grid().bpm() + " BPM")
                    .orElse("- BPM") + " / " + Durations.clock(tick / 20) + " / Next: "
                    + next.map(c -> c.type() + " " + c.string("target").orElse(c.string("name").orElse(""))
                            + " @ " + Durations.clock(c.atTick() / 20)).orElse("-");
        }).orElse("NEBUNIRU / Standby");
    }

    public String control(String action) {
        if (action.equals("blackout")) {
            plugin.fixtures().blackout();
            return "Blackout";
        }
        if (plugin.shows().get(DEMO).isEmpty()) return "Missing " + DEMO;
        plugin.shows().active().stream().filter(p -> p.show().id().equals(DEMO))
                .filter(p -> plugin.events().venueOf(p).isEmpty()).forEach(ShowPlayback::stop);
        if (!action.equals("stop")) {
            plugin.shows().playDemo(DEMO, () -> plugin.zones().playersIn("mainstage"), action.equals("loop"));
        }
        return DEMO + " / " + action;
    }
}
