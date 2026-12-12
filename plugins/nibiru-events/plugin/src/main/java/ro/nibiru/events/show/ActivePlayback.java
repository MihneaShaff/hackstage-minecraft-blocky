package ro.nibiru.events.show;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Location;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.Show;
import ro.nibiru.events.api.show.ShowAudience;
import ro.nibiru.events.api.show.ShowContext;
import ro.nibiru.events.api.show.ShowPlayback;
import ro.nibiru.events.util.Durations;
import ro.nibiru.events.util.EventClock;

/**
 * O rulare de show. Tick-ul curent vine din ceas: {@code (acum - startsAt) / 50ms}.
 *
 * <p>Regula de recuperare: un cue intarziat mai mult de {@code catchUpTicks}
 * (lag mare, server pornit in mijlocul show-ului) este sarit, ca sa nu explodeze
 * 50 de efecte deodata. Cue-urile cu {@code always: true} (ex. teleportari intre scene)
 * nu se sar niciodata.
 */
final class ActivePlayback implements ShowPlayback, ShowContext {

    private final UUID id = UUID.randomUUID();
    private final SimpleShowService service;
    private final Show show;
    private final ShowAudience audience;
    private final Instant startsAt;
    private final int catchUpTicks;

    private int nextCue;
    private int skipped;
    private boolean running = true;

    ActivePlayback(SimpleShowService service, Show show, ShowAudience audience, Instant startsAt, int catchUpTicks) {
        this.service = service;
        this.show = show;
        this.audience = audience;
        this.startsAt = startsAt;
        this.catchUpTicks = catchUpTicks;
    }

    /** Apelat in fiecare tick de server. */
    void tick(Instant now) {
        if (!running) {
            return;
        }
        int current = tickAt(now);
        if (current < 0) {
            return; // armat, asteapta startul
        }
        List<Cue> cues = show.cues();
        while (nextCue < cues.size() && cues.get(nextCue).atTick() <= current) {
            Cue cue = cues.get(nextCue++);
            boolean late = current - cue.atTick() > catchUpTicks;
            boolean always = Boolean.parseBoolean(cue.string("always").orElse("false"));
            if (late && !always) {
                skipped++;
                continue;
            }
            service.runCue(this, cue);
        }
        if (current >= show.durationTicks()) {
            finish();
        }
    }

    private int tickAt(Instant now) {
        long millis = Duration.between(startsAt, now).toMillis();
        return (int) Math.floorDiv(millis, Durations.MILLIS_PER_TICK);
    }

    private void finish() {
        running = false;
        service.onFinished(this);
    }

    int skipped() {
        return skipped;
    }

    // ------------------------------------------------------------------ ShowPlayback

    @Override
    public UUID id() {
        return id;
    }

    @Override
    public Show show() {
        return show;
    }

    @Override
    public Instant startsAt() {
        return startsAt;
    }

    @Override
    public int currentTick() {
        return tickAt(EventClock.now());
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public void stop() {
        if (running) {
            finish();
        }
    }

    // ------------------------------------------------------------------ ShowContext

    @Override
    public ShowPlayback playback() {
        return this;
    }

    @Override
    public ShowAudience audience() {
        return audience;
    }

    @Override
    public Optional<Location> anchor(String anchorId) {
        return service.zones().anchor(anchorId);
    }
}
