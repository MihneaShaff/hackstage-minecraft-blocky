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
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;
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

    private final Map<String, Location> positions = new HashMap<>();
    private double radius;

    @Override public void audienceRadius(double radius) { this.radius = radius; }

    @Override public void refreshAudience() {
        if (radius > 0) new HashSet<>(worlds.values()).forEach(world -> world.getPlayers().forEach(this::refresh));
    }

    private boolean nearby(String id, Player p) {
        return radius <= 0 || p.getLocation().distanceSquared(positions.get(id)) <= radius*radius;
    }

    private final Logger logger;
    private final Map<String, DummyTracker> trackers = new HashMap<>();
    private final Map<String, World> worlds = new HashMap<>();
    private final Map<String, Location> local = new HashMap<>();
    /** What each live tracker shows and where, so placing the same piece again keeps it instead of rebuilding it. */
    private final Map<String, String> modelOf = new HashMap<>();
    private final Map<String, Location> placedAt = new HashMap<>();
    private org.bukkit.scheduler.BukkitTask visibility;
    private final Set<String> missing = new HashSet<>();
    /** Placements whose model BetterModel hadn't loaded yet (it loads models after our plugin starts). */
    private final Map<String, Map.Entry<String, Location>> pending = new HashMap<>();

    public BetterModelRigs(Logger logger) {
        this.logger = logger;
    }

    @Override
    public void place(Fixture fixture, Location at) {
        fixture.modelId().ifPresent(model -> place(fixture.id(), model, at));
    }

    @Override
    public void place(String id, String model, Location at) {
        create(id, model, at, false);
    }

    @Override
    public void nearby(String id, String model, Location at) {
        DummyTracker tracker = trackers.get(id);
        if (tracker == null || tracker.isClosed()) create(id, model, at, true);
        else viewers(at, tracker);
    }

    private void viewers(Location at, DummyTracker tracker) {
        for (Player p : at.getWorld().getPlayers()) {
            if (at.distanceSquared(p.getLocation()) <= 56*56) show(tracker, p);
            else hide(tracker, p);
        }
    }

    private void create(String id, String model, Location at, boolean limited) {
        boolean wantLocal = limited || id.startsWith("wing-") || id.startsWith("backstage-");
        DummyTracker live = trackers.get(id);
        if (live != null && !live.isClosed() && local.containsKey(id) == wantLocal
                && Placement.same(modelOf.get(id), placedAt.get(id), model, at)) {
            if (wantLocal) viewers(at, live);
            else at.getWorld().getPlayers().stream().filter(p -> nearby(id, p)).forEach(player -> show(live, player));
            return;
        }
        remove(id);
        try {
            DummyTracker created = BetterModel.model(model)
                    .map(renderer -> renderer.create(BukkitAdapter.adapt(at))).orElse(null);
            if (created == null) {
                if (!limited) pending.put(id, Map.entry(model, at.clone()));
                if (missing.add(model)) {
                    logger.info("BetterModel: modelul " + model + " (" + id + ") nu e inca incarcat; reincerc dupa pornire.");
                }
                return;
            }
            pending.remove(id);
            trackers.put(id, created);
            worlds.put(id, at.getWorld());
            modelOf.put(id, model);
            placedAt.put(id, at.clone());
            if (radius > 0) positions.put(id,at.clone());
            created.animate("idle", LOOP);
            if (wantLocal) {
                local.put(id, at.clone());
                if (visibility == null) {
                    var plugin = org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(getClass());
                    visibility = org.bukkit.Bukkit.getScheduler().runTaskTimer(plugin, () ->
                        local.forEach((key, origin) -> {
                            var tracker = trackers.get(key);
                            if (tracker != null) origin.getWorld().getPlayers().forEach(player -> updateLocal(tracker, origin, player));
                        }), 1L, 10L);
                }
                viewers(at, created);
            } else at.getWorld().getPlayers().stream().filter(p -> nearby(id,p)).forEach(player -> show(created, player));
        } catch (RuntimeException | LinkageError e) {
            remove(id);
            logger.warning("BetterModel: nu pot afisa " + id + " (" + e + ")");
        }
    }

    /**
     * BetterModel finishes loading its models after the server starts, so pieces placed during our enable are retried
     * then: every 2 seconds for up to 30 seconds, until every model is found.
     */
    @EventHandler
    public void serverLoaded(ServerLoadEvent event) {
        Plugin plugin = org.bukkit.Bukkit.getPluginManager().getPlugin("NibiruEvents");
        if (plugin == null || pending.isEmpty()) {
            return;
        }
        int[] tries = {0};
        org.bukkit.Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            retryPending();
            if (pending.isEmpty() || ++tries[0] >= 15) {
                pending.forEach((id, entry) -> logger.warning("BetterModel: lipseste modelul " + entry.getKey() + " pentru " + id));
                task.cancel();
            }
        }, 40L, 40L);
    }

    /** Places every pending piece whose model BetterModel knows now. */
    public void retryPending() {
        for (Map.Entry<String, Map.Entry<String, Location>> e : Map.copyOf(pending).entrySet()) {
            if (BetterModel.model(e.getValue().getKey()).isPresent()) {
                place(e.getKey(), e.getValue().getKey(), e.getValue().getValue());
            }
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

    private static void updateLocal(DummyTracker tracker, Location origin, Player player) {
        if (origin.getWorld() == player.getWorld() && origin.distanceSquared(player.getLocation()) <= 56 * 56) show(tracker, player);
        else hide(tracker, player);
    }

    private void refresh(Player player) {
        trackers.forEach((id, tracker) -> {
            if (worlds.get(id) == player.getWorld() && local.containsKey(id)) {
                updateLocal(tracker, local.get(id), player);
            } else if (worlds.get(id) == player.getWorld() && nearby(id,player)) {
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
            placedAt.put(fixture.id(), at.clone());
            return existing;
        }
        place(fixture, at);
        return trackers.get(fixture.id());
    }

    private static String animationFor(Fixture fixture, String action) {
        return fixture.animations().getOrDefault(action, action);
    }

    @Override
    public boolean move(String id, Location at) {
        var tracker = trackers.get(id);
        if (tracker == null || tracker.isClosed() || worlds.get(id) != at.getWorld()) return false;
        if (radius > 0) positions.put(id,at.clone());
        placedAt.put(id, at.clone());
        tracker.location(BukkitAdapter.adapt(at));
        return true;
    }

    @Override
    public boolean attach(String model, org.bukkit.entity.Entity entity) {
        try {
            return BetterModel.model(model).map(renderer -> renderer.getOrCreate(BukkitAdapter.adapt(entity))).isPresent();
        } catch (RuntimeException | LinkageError e) {
            if (missing.add("attach " + model)) logger.warning("BetterModel: nu pot pune " + model + " pe o entitate (" + e + ")");
            return false;
        }
    }

    @Override
    public void remove(String fixtureId) {
        positions.remove(fixtureId);
        local.remove(fixtureId);
        if (local.isEmpty()) stopVisibility();
        worlds.remove(fixtureId);
        modelOf.remove(fixtureId);
        placedAt.remove(fixtureId);
        pending.remove(fixtureId);
        DummyTracker tracker = trackers.remove(fixtureId);
        if (tracker != null) {
            tracker.close();
        }
    }

    private void stopVisibility() {
        if (visibility != null) visibility.cancel();
        visibility = null;
        local.clear();
    }

    @Override
    public void closeAll() {
        stopVisibility();
        trackers.values().forEach(DummyTracker::close);
        trackers.clear();
        positions.clear();
        worlds.clear();
        modelOf.clear();
        placedAt.clear();
        missing.clear();
        pending.clear();
    }

    @Override
    public String describe() {
        return "BetterModel (" + trackers.size() + " modele active)";
    }
}
