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
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import ro.nibiru.events.api.fixture.Fixture;

/**
 * Modele BetterModel pentru echipamente. Fiecare fixture cu {@code model:} primeste un "dummy tracker"
 * (model fara entitate) in pozitia lui; actiunile pornesc animatii din fisierul .bbmodel.
 *
 * <p>Clasa e incarcata doar daca pluginul BetterModel e activ (altfel lipsesc clasele {@code kr.toxicity...}).
 * Modelele sunt echipament de scena, deci le vede toata lumea, nu doar publicul show-ului.
 */
public final class BetterModelRigs implements FixtureModels, Listener {

    /** Actiuni care tin cat timp echipamentul e aprins: animatia lor merge in bucla. */
    private static final Set<String> LOOPING = Set.of("on", "sweep", "strobe", "hold");
    private static final AnimationModifier LOOP = AnimationModifier.builder().type(AnimationIterator.Type.LOOP).build();

    private final Logger logger;
    private final Map<String, DummyTracker> trackers = new HashMap<>();
    private final Map<String, World> worlds = new HashMap<>();
    private final Set<String> missing = new HashSet<>();

    public BetterModelRigs(Logger logger) {
        this.logger = logger;
    }

    @Override
    public void place(Fixture fixture, Location at) {
        fixture.modelId().ifPresent(model -> place(fixture.id(), model, at));
    }

    @Override
    public void place(String id, String model, Location at) {
        remove(id);
        try {
            DummyTracker created = BetterModel.model(model)
                    .map(renderer -> renderer.create(BukkitAdapter.adapt(at))).orElse(null);
            if (created == null) {
                if (missing.add(model)) {
                    logger.warning("BetterModel: lipsește modelul " + model + " pentru " + id);
                }
                return;
            }
            trackers.put(id, created);
            worlds.put(id, at.getWorld());
            created.animate("idle", LOOP);
            at.getWorld().getPlayers().forEach(player -> show(created, player));
        } catch (RuntimeException | LinkageError e) {
            remove(id);
            logger.warning("BetterModel: nu pot afișa " + id + " (" + e + ")");
        }
    }

    private static void show(DummyTracker tracker, Player player) {
        if (!tracker.isClosed() && !tracker.isSpawned(player.getUniqueId())) {
            tracker.spawn(BukkitAdapter.adapt(player));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent event) {
        refresh(event.getPlayer());
    }

    @EventHandler
    public void changeWorld(PlayerChangedWorldEvent event) {
        refresh(event.getPlayer());
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        trackers.values().forEach(tracker -> hide(tracker, event.getPlayer()));
    }

    private static void hide(DummyTracker tracker, Player player) {
        if (!tracker.isClosed() && tracker.isSpawned(player.getUniqueId())) {
            tracker.remove(BukkitAdapter.adapt(player));
        }
    }

    private void refresh(Player player) {
        trackers.forEach((id, tracker) -> {
            if (worlds.get(id) == player.getWorld()) {
                show(tracker, player);
            } else {
                hide(tracker, player);
            }
        });
    }

    @Override
    public void animate(Fixture fixture, Location at, String action) {
        if (fixture.modelId().isEmpty()) {
            return;
        }
        DummyTracker tracker = action.equals("off") ? trackers.get(fixture.id()) : tracker(fixture, at);
        if (tracker == null || tracker.isClosed()) {
            return;
        }
        if (action.equals("off") || LOOPING.contains(action)) {
            for (String looping : LOOPING) {
                String previous = animationFor(fixture, looping);
                if (!previous.equals("idle")) {
                    tracker.stopAnimation(previous);
                }
            }
        }
        String animation = animationFor(fixture, action);
        AnimationModifier modifier = LOOPING.contains(action) ? LOOP : AnimationModifier.DEFAULT_WITH_PLAY_ONCE;
        tracker.animate(animation, modifier);
    }

    private DummyTracker tracker(Fixture fixture, Location at) {
        DummyTracker existing = trackers.get(fixture.id());
        if (existing != null && !existing.isClosed() && worlds.get(fixture.id()) == at.getWorld()) {
            existing.location(BukkitAdapter.adapt(at));
            return existing;
        }
        place(fixture, at);
        return trackers.get(fixture.id());
    }

    private static String animationFor(Fixture fixture, String action) {
        return fixture.animations().getOrDefault(action, action);
    }

    @Override
    public void remove(String fixtureId) {
        worlds.remove(fixtureId);
        DummyTracker tracker = trackers.remove(fixtureId);
        if (tracker != null) {
            tracker.close();
        }
    }

    @Override
    public void closeAll() {
        trackers.values().forEach(DummyTracker::close);
        trackers.clear();
        worlds.clear();
        missing.clear();
    }

    @Override
    public String describe() {
        return "BetterModel (" + trackers.size() + " modele active)";
    }
}
