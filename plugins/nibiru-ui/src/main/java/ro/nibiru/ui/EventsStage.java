package ro.nibiru.ui;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ro.nibiru.events.api.NibiruEvents;
import ro.nibiru.events.api.NibiruEventsApi;
import ro.nibiru.events.api.fixture.FixtureAction;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.ShowContext;
import ro.nibiru.events.api.show.ShowPlayback;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** {@link Stage} on top of NibiruEvents. Only loaded when that plugin is there. Also teaches its shows our cue types. */
final class EventsStage implements Stage {

    private static final Set<String> FLASH_OWN = Set.of("target", "targets", "pattern", "always", "_step", "_beat_ms", "_lead_ms");
    private static final int TICKS = 20;

    private final NibiruEventsApi api = NibiruEvents.api();

    EventsStage(Cues cues) {
        api.shows().registerCueHandler("screens", (cue, ctx) -> cues.screens(cue.requireString("show")));
        api.shows().registerCueHandler("headline", (cue, ctx) -> cues.headline(ctx.audience().players(),
                words(cue.params().get("title")), words(cue.params().get("subtitle")), cue.number("stay", 3)));
        api.shows().registerCueHandler("flash", (cue, ctx) -> flash(cue, ctx, cues));
    }

    private void flash(Cue cue, ShowContext ctx, Cues cues) {
        Collection<? extends Player> viewers = cues.flash(ctx.audience().players());
        if (viewers.isEmpty()) return;
        Map<String, Object> params = new HashMap<>(cue.params());
        params.keySet().removeAll(FLASH_OWN);
        List<String> targets = cue.strings("targets").isEmpty() ? cue.strings("target") : cue.strings("targets");
        api.fixtures().trigger(targets, cue.string("pattern").orElse("all"),
                new FixtureAction("flash", params, viewers, cue.number("_beat_ms", 0), (int) cue.number("_step", 0)));
    }

    /** {@code {ro: ..., en: ...}} or one text for both. */
    private static Words words(Object raw) {
        if (raw instanceof Map<?, ?> both) return new Words(text(both.get("ro")), text(both.get("en")));
        return new Words(text(raw), text(raw));
    }

    private static String text(Object raw) {
        return raw == null ? "" : raw.toString();
    }

    @Override
    public boolean alive() {
        try {
            return NibiruEvents.api() == api;
        } catch (IllegalStateException e) {
            return false;
        }
    }

    @Override
    public List<Show> shows() {
        return api.shows().all().stream().map(s -> new Show(s.id(), s.name())).toList();
    }

    @Override
    public Optional<Running> running() {
        ShowPlayback last = null;
        for (ShowPlayback p : api.shows().active()) last = p;
        return Optional.ofNullable(last).map(p -> new Running(p.show().id(), p.show().name(),
                Math.max(0, p.currentTick()) / TICKS, p.show().durationTicks() / TICKS));
    }

    @Override
    public void play(String show, Instant at) {
        api.shows().play(show, Bukkit::getOnlinePlayers, at);
    }

    @Override
    public void stop() {
        List.copyOf(api.shows().active()).forEach(ShowPlayback::stop);
    }

    @Override
    public void blackout() {
        api.fixtures().blackout();
    }

    @Override
    public int count(List<String> targets) {
        Set<Object> all = new HashSet<>();
        targets.forEach(t -> all.addAll(api.fixtures().resolve(t)));
        return all.size();
    }

    @Override
    public void trigger(List<String> targets, String pattern, int step, String action, Map<String, Object> params, Collection<? extends Player> viewers) {
        api.fixtures().trigger(targets, pattern, new FixtureAction(action, params, viewers, 0, step));
    }
}
