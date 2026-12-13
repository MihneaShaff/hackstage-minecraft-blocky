package ro.nibiru.core;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.tracker.DummyTracker;
import kr.toxicity.model.api.tracker.ModelScaler;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Four single-bone packet displays. No world entities, chunk loads or persistent passengers. */
final class SkyTraffic implements Runnable {
    private record Route(String model, int x, int y, int z, int rx, int rz, int seconds) {
        Location sample(World world, double time) {
            double a = time % seconds * (Math.TAU / seconds);
            double yaw = Math.toDegrees(Math.atan2(rx * Math.sin(a), rz * Math.cos(a)));
            return new Location(world, x + rx * Math.cos(a), y + 3 * Math.sin(3 * a),
                    z + rz * Math.sin(a), (float) yaw, 0);
        }
    }

    private static final List<Route> ROUTES = List.of(
            new Route("sky_saucer", -55, 155, -24, 178, 116, 337),
            new Route("sky_bus", 110, 147, 156, 162, 137, 301),
            new Route("sky_cargo", -131, 160, -133, 200, 125, 457),
            new Route("sky_taxi", 140, 136, -74, 145, 153, 241));
    private final Map<Route, DummyTracker> active = new HashMap<>();
    private final NibiruCore plugin;
    private final BukkitTask task;
    private final double rangeSquared, speed;
    private final float scale;
    private int tick;

    SkyTraffic(NibiruCore plugin) {
        this.plugin = plugin;
        var config = plugin.getConfig();
        rangeSquared = Math.pow(Math.clamp(config.getInt("sky.range", 176), 32, 320), 2);
        speed = Math.clamp(config.getDouble("sky.speed", 1), 0.1, 3);
        scale = (float) Math.clamp(config.getDouble("sky.scale", 2.5), 0.5, 5);
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this, 20, 1);
    }

    @Override public void run() {
        World world = plugin.getServer().getWorld(plugin.getConfig().getString("build-world", "world"));
        if (world == null) return;
        double time = plugin.api().clock().now().toEpochMilli() * 0.001 * speed;
        boolean refresh = tick++ % 10 == 0;
        for (Route route : ROUTES) {
            DummyTracker ship = active.get(route);
            if (ship != null && ship.isClosed()) {
                active.remove(route);
                ship = null;
            }
            if (ship == null && !refresh) continue;
            Location at = route.sample(world, time);
            if (ship != null) ship.location(BukkitAdapter.adapt(at));
            if (!refresh) continue;
            boolean seen = false;
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                if (p.getWorld() != world || p.getLocation().distanceSquared(at) > rangeSquared) {
                    if (ship != null && ship.isSpawned(p.getUniqueId())) ship.remove(BukkitAdapter.adapt(p));
                    continue;
                }
                seen = true;
                if (ship == null) {
                    var model = BetterModel.model(route.model);
                    if (model.isEmpty()) break; // model pack may still be loading
                    ship = model.get().create(BukkitAdapter.adapt(at));
                    ship.scaler(ModelScaler.value(scale));
                    active.put(route, ship);
                }
                if (!ship.isSpawned(p.getUniqueId())) ship.spawn(BukkitAdapter.adapt(p));
            }
            if (!seen && ship != null) active.remove(route).close();
        }
    }

    void stop() {
        task.cancel();
        active.values().forEach(DummyTracker::close);
        active.clear();
    }
}
