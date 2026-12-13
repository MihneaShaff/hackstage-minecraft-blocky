package ro.nibiru.core.service.path;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import ro.nibiru.core.api.path.PathFinder;
import ro.nibiru.core.api.path.Route;
import ro.nibiru.core.api.path.RouteOptions;
import ro.nibiru.core.api.path.RoutePoint;
import ro.nibiru.core.api.zone.Cuboid;
import ro.nibiru.core.api.zone.ZoneService;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.logging.Level;

/**
 * The {@link PathFinder}: keeps a {@link WalkChunk} map of every world and searches on it.
 *
 * <p>Main thread: one chunk snapshot takes a few hundredths of a millisecond, and the pump stops after {@link #BUDGET}
 * per tick, so building the map is spread out. Everything else happens on one worker thread. Chunks that are not loaded
 * are loaded asynchronously and never generated.
 */
public final class PathService implements PathFinder, Listener {

    /** Main-thread time per tick for snapshots and block shapes, in nanoseconds. */
    private static final long BUDGET = 1_500_000;
    private static final int LOADING_AT_ONCE = 24;
    /** Blocks that plugins set don't fire events: look again at the chunks under a route after this long. */
    private static final long RECHECK = Duration.ofMinutes(2).toNanos();
    /** How many chunks around the straight line to look at: close first, then further if there is no way. */
    private static final int[] MARGINS = {3, 10, 34};
    /** A route this much longer than the straight line is worth a look at a bigger area. */
    private static final double DETOUR = 2.6;

    private record Key(UUID world, long chunk) {
    }

    private static final class WorldMap {
        final Map<Long, WalkChunk> chunks = new ConcurrentHashMap<>();
        final Set<Long> dirty = ConcurrentHashMap.newKeySet();
    }

    private static final class Request {
        final World world;
        final double[] from, to;
        final RouteOptions options;
        final List<Cuboid> avoid;
        final CompletableFuture<Route> answer = new CompletableFuture<>();
        final long asked = System.nanoTime(), deadline;
        final Set<Long> waiting = new HashSet<>();
        int round;
        int expanded;
        Finder.Answer kept;

        Request(World world, Location from, Location to, RouteOptions options, List<Cuboid> avoid) {
            this.world = world;
            this.from = new double[]{from.getX(), from.getY(), from.getZ()};
            this.to = new double[]{to.getX(), to.getY(), to.getZ()};
            this.options = options;
            this.avoid = avoid;
            this.deadline = asked + options.limit().toNanos();
        }
    }

    /** What the last searches cost, for {@code /nebuniru path}. */
    public record Stats(int chunks, int cells, int shapes, int queued, long routes, double lastSearchMs, int lastExpanded,
                        double worstTickMs, double totalTickMs) {
    }

    private final Plugin plugin;
    private final ZoneService zones;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "NibiruCore-paths");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });
    private final BlockShapes shapes = new BlockShapes();
    private final Map<UUID, WorldMap> worlds = new ConcurrentHashMap<>();
    /** Worker thread only. */
    private final Set<Request> open = new LinkedHashSet<>();

    // Main thread only: chunks to take a snapshot of, wanted ones before the rest.
    private final ArrayDeque<Key> wanted = new ArrayDeque<>(), later = new ArrayDeque<>();
    private final Set<Key> queued = new HashSet<>();
    private final ArrayDeque<Runnable> learning = new ArrayDeque<>();
    private int loading;
    private List<Cuboid> closed = List.of();
    private BukkitTask task;

    private volatile long routes;
    private volatile double lastSearchMs;
    private volatile int lastExpanded;
    /** CPU time of the main thread, so a busy machine doesn't count as our work. */
    private double worstTickMs, totalTickMs;
    private final ThreadMXBean cpu = ManagementFactory.getThreadMXBean();

    public PathService(Plugin plugin, ZoneService zones) {
        this.plugin = plugin;
        this.zones = zones;
    }

    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::pump, 1L, 1L);
        warmUp();
    }

    public void stop() {
        if (task != null) task.cancel();
        worker.shutdownNow();
    }

    /** {@code path-finder} in config.yml: boxes closed to everybody. */
    public void loadConfig(ConfigurationSection config) {
        List<Cuboid> boxes = new ArrayList<>();
        // No default here: a server with an older config.yml gets the boxes from the one in the jar.
        List<?> list = config.getList("path-finder.avoid");
        for (Object entry : list == null ? List.of() : list) {
            if (entry instanceof List<?> l && l.size() == 6 && l.stream().allMatch(Number.class::isInstance)) {
                int[] v = l.stream().mapToInt(o -> ((Number) o).intValue()).toArray();
                boxes.add(Cuboid.of(v[0], v[1], v[2], v[3], v[4], v[5]));
            } else {
                plugin.getLogger().warning("path-finder.avoid: expected [x1, y1, z1, x2, y2, z2], got " + entry);
            }
        }
        closed = List.copyOf(boxes);
    }

    /** Reads the whole site slowly after a start, so the first long route doesn't have to wait for its chunks. */
    private void warmUp() {
        List<Integer> box = plugin.getConfig().getIntegerList("path-finder.warm-up");
        World world = Bukkit.getWorld(plugin.getConfig().getString("build-world", "world"));
        if (box.size() != 4 || world == null) return;
        List<Long> keys = new ArrayList<>();
        for (int x = box.get(0) >> 4; x <= box.get(2) >> 4; x++)
            for (int z = box.get(1) >> 4; z <= box.get(3) >> 4; z++) keys.add(Chunk.getChunkKey(x, z));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            long begun = System.nanoTime();
            need(world, keys, later);
            plugin.getLogger().info("Path finder: reading " + keys.size() + " chunks in the background");
            BukkitTask[] watch = new BukkitTask[1];
            watch[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                if (!map(world).chunks.keySet().containsAll(keys)) return;
                watch[0].cancel();
                plugin.getLogger().info(String.format("Path finder ready: %d chunks in %.0f s, main thread %.0f ms in all, at most %.1f ms in a tick",
                        keys.size(), (System.nanoTime() - begun) / 1e9, totalTickMs, worstTickMs));
            }, 20L, 20L);
        }, 200L);
    }

    // ------------------------------------------------------------------ PathFinder

    @Override
    public CompletableFuture<Route> route(Location from, Location to, RouteOptions options) {
        World world = from.getWorld();
        if (world == null || to.getWorld() != world) {
            return CompletableFuture.completedFuture(new Route(Route.Status.NO_ROUTE, List.of(), 0, Duration.ZERO));
        }
        List<Cuboid> avoid = new ArrayList<>(options.avoid());
        avoid.addAll(closed);
        zones.withTag("no-route").stream().filter(z -> z.world().equals(world.getName())).forEach(z -> avoid.add(z.box()));
        Request r = new Request(world, from, to, options, List.copyOf(avoid));
        work(() -> {
            open.add(r);
            advance(r);
        });
        Bukkit.getScheduler().runTaskLater(plugin, () -> work(() -> {
            if (open.contains(r)) finish(r, r.kept != null ? r.kept.status() : Route.Status.TIMED_OUT,
                    r.kept != null ? r.kept.points() : List.of());
        }), Math.max(1, options.limit().toMillis() / 50 + 1));
        return r.answer;
    }

    @Override
    public void changed(World world, int x1, int z1, int x2, int z2) {
        for (int x = Math.min(x1, x2) >> 4; x <= Math.max(x1, x2) >> 4; x++)
            for (int z = Math.min(z1, z2) >> 4; z <= Math.max(z1, z2) >> 4; z++) changed(world, Chunk.getChunkKey(x, z));
    }

    private void changed(World world, long key) {
        WorldMap map = worlds.get(world.getUID());
        if (map != null && map.chunks.containsKey(key)) map.dirty.add(key);
    }

    public Stats stats() {
        int chunks = 0, cells = 0;
        for (WorldMap m : worlds.values()) {
            chunks += m.chunks.size();
            for (WalkChunk c : m.chunks.values()) cells += c.height.length;
        }
        return new Stats(chunks, cells, shapes.size(), queued.size(), routes, lastSearchMs, lastExpanded, worstTickMs, totalTickMs);
    }

    // ------------------------------------------------------------------ worker thread

    private void work(Runnable job) {
        try {
            worker.execute(() -> {
                try {
                    job.run();
                } catch (RuntimeException | Error e) {
                    plugin.getLogger().log(Level.SEVERE, "Path finder", e);
                }
            });
        } catch (RejectedExecutionException e) {
            // shutting down
        }
    }

    private WorldMap map(World world) {
        return worlds.computeIfAbsent(world.getUID(), k -> new WorldMap());
    }

    /** Asks for the chunks this round needs, or searches when they are all here. */
    private void advance(Request r) {
        WorldMap map = map(r.world);
        int[] box = Finder.box(r.from, r.to, MARGINS[r.round]);
        for (int x = box[0]; x <= box[2]; x++) {
            for (int z = box[1]; z <= box[3]; z++) {
                long key = Chunk.getChunkKey(x, z);
                if (!map.chunks.containsKey(key) || map.dirty.contains(key)) r.waiting.add(key);
            }
        }
        if (!r.waiting.isEmpty()) {
            List<Long> keys = List.copyOf(r.waiting);
            main(() -> need(r.world, keys, wanted));
            return;
        }
        long begun = System.nanoTime();
        Finder.Answer a;
        try {
            a = Finder.find((cx, cz) -> map.chunks.get(Chunk.getChunkKey(cx, cz)), r.from, r.to, r.options.reach(), r.options.gentle(), r.avoid,
                    MARGINS[r.round], r.deadline);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Path finder", e);
            finish(r, Route.Status.NO_ROUTE, List.of());
            return;
        }
        lastSearchMs = (System.nanoTime() - begun) / 1e6;
        lastExpanded = a.expanded();
        boolean found = a.status() == Route.Status.FOUND;
        if (r.kept != null && (!found || a.detour() >= r.kept.detour())) a = r.kept;
        boolean more = a.outside() && r.round + 1 < MARGINS.length && System.nanoTime() < r.deadline
                && (a.status() == Route.Status.NO_ROUTE || found && a.detour() > DETOUR && r.round == 0);
        if (more) {
            if (found) r.kept = a;
            r.round++;
            advance(r);
            return;
        }
        finish(r, a.status(), a.points());
        // Without a route the two ends are what may have changed: something was built there, or taken away.
        recheck(r, a.status() == Route.Status.FOUND ? a.points()
                : List.of(new RoutePoint(r.from[0], r.from[1], r.from[2], 0), new RoutePoint(r.to[0], r.to[1], r.to[2], 8)));
    }

    private void finish(Request r, Route.Status status, List<RoutePoint> points) {
        if (!open.remove(r)) return;
        routes++;
        Route route = new Route(status, points, points.isEmpty() ? 0 : points.getLast().at(), Duration.ofNanos(System.nanoTime() - r.asked));
        main(() -> r.answer.complete(route));
    }

    private void recheck(Request r, List<RoutePoint> points) {
        WorldMap map = map(r.world);
        Set<Long> old = new LinkedHashSet<>();
        long now = System.nanoTime();
        for (double at = 0, end = points.getLast().at(); at <= end; at += 8) {
            RoutePoint p = new Route(Route.Status.FOUND, points, end, Duration.ZERO).at(at);
            int cx = (int) Math.floor(p.x()) >> 4, cz = (int) Math.floor(p.z()) >> 4;
            for (int x = cx - 1; x <= cx + 1; x++) {
                for (int z = cz - 1; z <= cz + 1; z++) {
                    WalkChunk c = map.chunks.get(Chunk.getChunkKey(x, z));
                    if (c != null && now - c.checkedAt > RECHECK) old.add(Chunk.getChunkKey(x, z));
                }
            }
        }
        if (!old.isEmpty()) main(() -> need(r.world, old, later));
    }

    private void compile(World world, long key, ChunkSnapshot snapshot) {
        WalkChunk chunk = WalkChunk.nothing();
        if (snapshot != null) {
            Set<BlockData> unknown = new HashSet<>();
            int min = world.getMinHeight(), max = world.getMaxHeight();
            boolean[] empty = new boolean[(max - min) >> 4];
            int low = max, high = min;
            for (int i = 0; i < empty.length; i++) {
                empty[i] = snapshot.isSectionEmpty(i);
                if (!empty[i]) {
                    low = Math.min(low, min + i * 16);
                    high = min + i * 16 + 16;
                }
            }
            BlockData[] last = new BlockData[1];
            Shape[] lastShape = new Shape[1];
            WalkChunk built = low >= high ? WalkChunk.nothing() : WalkChunk.build((x, y, z) -> {
                if (empty[(y - min) >> 4]) return Shape.AIR;
                BlockData data = snapshot.getBlockData(x, y, z);
                if (data.equals(last[0])) return lastShape[0];
                Shape s = shapes.get(data);
                if (s == null) {
                    unknown.add(data);
                    s = Shape.AIR;
                }
                last[0] = data;
                lastShape[0] = s;
                return s;
            }, low, high);
            if (!unknown.isEmpty()) {
                main(() -> learning.add(() -> {
                    Location at = world.getSpawnLocation();
                    unknown.forEach(d -> shapes.learn(d, at));
                    work(() -> compile(world, key, snapshot));
                }));
                return;
            }
            chunk = built;
        }
        WorldMap map = map(world);
        WalkChunk before = map.chunks.get(key);
        if (before != null && before.hash == chunk.hash) before.checkedAt = System.nanoTime();
        else map.chunks.put(key, chunk);
        main(() -> queued.remove(new Key(world.getUID(), key)));
        for (Request r : List.copyOf(open)) {
            if (r.world == world && r.waiting.remove(key) && r.waiting.isEmpty()) advance(r);
        }
    }

    // ------------------------------------------------------------------ main thread

    private void main(Runnable job) {
        if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, job);
    }

    private void need(World world, Collection<Long> keys, ArrayDeque<Key> queue) {
        for (long key : keys) {
            Key k = new Key(world.getUID(), key);
            if (queued.add(k)) queue.add(k);
            else if (queue == wanted && later.remove(k)) wanted.add(k);
        }
    }

    private void pump() {
        if (wanted.isEmpty() && later.isEmpty() && learning.isEmpty()) return;
        long begun = System.nanoTime(), used = cpu.getCurrentThreadCpuTime();
        while (System.nanoTime() - begun < BUDGET) {
            if (!learning.isEmpty()) {
                learning.poll().run();
                continue;
            }
            if (loading >= LOADING_AT_ONCE) break;
            boolean urgent = !wanted.isEmpty();
            Key k = urgent ? wanted.poll() : later.poll();
            if (k == null) break;
            snapshot(k);
            if (!urgent) break; // the background reading is never in a hurry: one chunk per tick
        }
        double ms = (cpu.getCurrentThreadCpuTime() - used) / 1e6;
        totalTickMs += ms;
        worstTickMs = Math.max(worstTickMs, ms);
    }

    private void snapshot(Key k) {
        World world = Bukkit.getWorld(k.world());
        if (world == null) {
            queued.remove(k);
            return;
        }
        WorldMap map = map(world);
        int cx = (int) k.chunk(), cz = (int) (k.chunk() >> 32);
        if (world.isChunkLoaded(cx, cz)) {
            take(world, k.chunk(), map, world.getChunkAt(cx, cz));
            return;
        }
        loading++;
        world.getChunkAtAsync(cx, cz, false).whenComplete((chunk, error) -> {
            loading--;
            if (error != null) plugin.getLogger().log(Level.WARNING, "Path finder: chunk " + cx + " " + cz, error);
            take(world, k.chunk(), map, chunk);
        });
    }

    private void take(World world, long key, WorldMap map, Chunk chunk) {
        map.dirty.remove(key);
        ChunkSnapshot snapshot = chunk == null ? null : chunk.getChunkSnapshot(false, false, false);
        work(() -> compile(world, key, snapshot));
    }

    private void changed(Block block) {
        changed(block.getWorld(), Chunk.getChunkKey(block.getX() >> 4, block.getZ() >> 4));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        changed(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        changed(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) {
        changed(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucket(PlayerBucketFillEvent e) {
        changed(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(BlockExplodeEvent e) {
        e.blockList().forEach(this::changed);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        e.blockList().forEach(this::changed);
    }

    @EventHandler
    public void onUnload(WorldUnloadEvent e) {
        worlds.remove(e.getWorld().getUID());
    }
}
