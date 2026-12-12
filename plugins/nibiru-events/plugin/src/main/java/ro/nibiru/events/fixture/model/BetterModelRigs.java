package ro.nibiru.events.fixture.model;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.tracker.DummyTracker;
import org.bukkit.Location;
import ro.nibiru.events.api.fixture.Fixture;

/**
 * Modele BetterModel pentru echipamente. Fiecare fixture cu {@code model:} primeste un "dummy tracker"
 * (model fara entitate) in pozitia lui; actiunile pornesc animatii din fisierul .bbmodel.
 *
 * <p>Clasa e incarcata doar daca pluginul BetterModel e activ (altfel lipsesc clasele {@code kr.toxicity...}).
 * Modelele sunt echipament de scena, deci le vede toata lumea, nu doar publicul show-ului.
 */
public final class BetterModelRigs implements FixtureModels {

    /** Actiuni care tin cat timp echipamentul e aprins: animatia lor merge in bucla. */
    private static final Set<String> LOOPING = Set.of("on", "sweep", "strobe", "hold");
    private static final AnimationModifier LOOP = AnimationModifier.builder().type(AnimationIterator.Type.LOOP).build();

    private final Logger logger;
    private final Map<String, DummyTracker> trackers = new HashMap<>();
    private final Set<String> missing = new HashSet<>();

    public BetterModelRigs(Logger logger) {
        this.logger = logger;
    }

    @Override
    public void animate(Fixture fixture, Location at, String action) {
        if (fixture.modelId().isEmpty()) {
            return;
        }
        DummyTracker tracker = tracker(fixture, at);
        if (tracker == null) {
            return;
        }
        if (action.equals("off")) {
            for (String looping : LOOPING) {
                tracker.stopAnimation(animationFor(fixture, looping));
            }
        }
        String animation = animationFor(fixture, action);
        AnimationModifier modifier = LOOPING.contains(action) ? LOOP : AnimationModifier.DEFAULT_WITH_PLAY_ONCE;
        tracker.animate(animation, modifier);
    }

    private DummyTracker tracker(Fixture fixture, Location at) {
        DummyTracker existing = trackers.get(fixture.id());
        if (existing != null && !existing.isClosed()) {
            existing.location(BukkitAdapter.adapt(at));
            return existing;
        }
        String model = fixture.modelId().orElseThrow();
        DummyTracker created = BetterModel.model(model)
                .map(renderer -> renderer.create(BukkitAdapter.adapt(at)))
                .orElse(null);
        if (created == null) {
            if (missing.add(model)) {
                logger.warning("BetterModel: modelul '" + model + "' (fixture " + fixture.id()
                        + ") nu exista in plugins/BetterModel/models/. Efectele merg si fara el.");
            }
            return null;
        }
        trackers.put(fixture.id(), created);
        return created;
    }

    private static String animationFor(Fixture fixture, String action) {
        return fixture.animations().getOrDefault(action, action);
    }

    @Override
    public void remove(String fixtureId) {
        DummyTracker tracker = trackers.remove(fixtureId);
        if (tracker != null) {
            tracker.close();
        }
    }

    @Override
    public void closeAll() {
        trackers.values().forEach(DummyTracker::close);
        trackers.clear();
        missing.clear();
    }

    @Override
    public String describe() {
        return "BetterModel (" + trackers.size() + " modele active)";
    }
}
