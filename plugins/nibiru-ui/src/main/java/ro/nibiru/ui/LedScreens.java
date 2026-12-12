package ro.nibiru.ui;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.event.CreateDummyTrackerEvent;
import kr.toxicity.model.api.event.CreateEntityTrackerEvent;
import kr.toxicity.model.api.event.ModelEventListener;
import kr.toxicity.model.api.tracker.Tracker;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Switches what the LED screens of the stage play. It listens for every model called {@code stage_screen_*}, so it
 * doesn't matter who puts them up: NibiruProps, a fixture's {@code model:} or BetterModel's own command. Only loaded
 * when BetterModel is there, and all calls on a model run on that model's own thread.
 */
final class LedScreens {

    private static final String PREFIX = "stage_screen_";

    private final Set<Tracker> screens = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private final List<ModelEventListener> listeners;
    private volatile String show = Desk.SCREENS.getFirst();
    private volatile boolean late;

    LedScreens() {
        var bus = BetterModel.eventBus();
        listeners = List.of(bus.subscribe(() -> true, CreateDummyTrackerEvent.class, e -> found(e.tracker())),
                bus.subscribe(() -> true, CreateEntityTrackerEvent.class, e -> found(e.tracker())));
    }

    private void found(Tracker t) {
        if (!t.name().startsWith(PREFIX)) return;
        screens.add(t);
        late = true;
    }

    /** Whoever puts a screen up starts its "idle" right after we hear of it, so new ones join the others a moment later. */
    void catchUp() {
        if (!late) return;
        late = false;
        if (!show.equals(Desk.SCREENS.getFirst())) show(show);
    }

    void show(String animation) {
        show = animation;
        synchronized (screens) {
            screens.removeIf(Tracker::isClosed);
            screens.forEach(this::play);
        }
    }

    private void play(Tracker t) {
        t.task(() -> {
            String now = show;
            Desk.SCREENS.forEach(t::stopAnimation);
            t.animate(now);
        });
    }

    String showing() {
        return show;
    }

    int count() {
        synchronized (screens) {
            screens.removeIf(Tracker::isClosed);
            return screens.size();
        }
    }

    void close() {
        listeners.forEach(ModelEventListener::unregister);
    }
}
