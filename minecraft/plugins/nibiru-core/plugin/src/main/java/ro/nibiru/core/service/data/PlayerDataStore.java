package ro.nibiru.core.service.data;

import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.data.PlayerDataService;
import ro.nibiru.core.api.data.PlayerStore;
import ro.nibiru.core.service.YamlIO;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * {@code <dir>/<uuid>.yml}, one top-level section per namespace:
 * <pre>
 * events:
 *   shows_seen: 3
 *   stats.last_show: opening
 * </pre>
 * Files load lazily (preloaded off-thread at login) and are written by {@link #flush} / {@link #unload}.
 */
public final class PlayerDataStore implements PlayerDataService {

    private final Path dir;
    private final Logger log;
    private final Map<UUID, PlayerFile> cache = new ConcurrentHashMap<>();
    private final Map<String, Namespace> namespaces = new ConcurrentHashMap<>();

    public PlayerDataStore(Path dir, Logger log) {
        this.dir = dir;
        this.log = log;
    }

    private static final class PlayerFile {
        final Map<String, Map<String, Object>> data = new TreeMap<>();
        boolean dirty;
    }

    @Override
    public PlayerStore namespace(String namespace) {
        Ids.require(namespace, "player-data namespace");
        return namespaces.computeIfAbsent(namespace, Namespace::new);
    }

    /** Loads a player's file into the cache (blocking I/O; call off the main thread when possible). */
    public void preload(UUID player) {
        file(player);
    }

    private PlayerFile file(UUID player) {
        return cache.computeIfAbsent(player, this::read);
    }

    private PlayerFile read(UUID player) {
        PlayerFile f = new PlayerFile();
        try {
            YamlIO.read(path(player)).forEach((ns, section) -> {
                if (!Ids.isValid(ns)) return;
                Map<String, Object> values = new TreeMap<>();
                YamlIO.map(section).forEach((k, v) -> {
                    if (Ids.isValidKey(k) && v != null) values.put(k, v);
                });
                f.data.put(ns, values);
            });
        } catch (IOException | RuntimeException e) {
            log.log(Level.SEVERE, "Could not read player data " + path(player) + " (starting empty, file kept)", e);
        }
        return f;
    }

    public Path path(UUID player) {
        return dir.resolve(player + ".yml");
    }

    /** Writes every changed file (blocking I/O). */
    public void flush() {
        for (UUID uuid : List.copyOf(cache.keySet())) save(uuid);
    }

    /** Writes the player's file if changed and drops it from the cache (blocking I/O). */
    public void unload(UUID player) {
        save(player);
        cache.remove(player);
    }

    private void save(UUID player) {
        PlayerFile f = cache.get(player);
        if (f == null) return;
        Map<String, Object> snapshot;
        synchronized (f) {
            if (!f.dirty) return;
            snapshot = new LinkedHashMap<>();
            f.data.forEach((ns, values) -> {
                if (!values.isEmpty()) snapshot.put(ns, new TreeMap<>(values));
            });
            f.dirty = false;
        }
        try {
            YamlIO.write(path(player), snapshot, null);
        } catch (IOException e) {
            synchronized (f) {
                f.dirty = true;
            }
            log.log(Level.SEVERE, "Could not save player data " + path(player), e);
        }
    }

    static Object checkValue(Object value) {
        if (value == null || value instanceof String || value instanceof Boolean) return value;
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return ((Number) value).longValue();
        }
        if (value instanceof Double || value instanceof Float) {
            double d = ((Number) value).doubleValue();
            if (!Double.isFinite(d)) throw new IllegalArgumentException("Non-finite number");
            return d;
        }
        if (value instanceof List<?> list) {
            List<String> out = new ArrayList<>(list.size());
            for (Object o : list) {
                if (!(o instanceof String s)) throw new IllegalArgumentException("Lists may only contain strings");
                out.add(s);
            }
            return List.copyOf(out);
        }
        throw new IllegalArgumentException("Unsupported player-data value type: " + value.getClass().getName());
    }

    private final class Namespace implements PlayerStore {
        private final String ns;

        Namespace(String ns) {
            this.ns = ns;
        }

        @Override
        public String namespace() {
            return ns;
        }

        @Override
        public Optional<Object> get(UUID player, String key) {
            PlayerFile f = file(player);
            synchronized (f) {
                Map<String, Object> values = f.data.get(ns);
                return Optional.ofNullable(values == null ? null : values.get(key));
            }
        }

        @Override
        public void set(UUID player, String key, Object value) {
            Ids.requireKey(key, "player-data key");
            Object v = checkValue(value);
            PlayerFile f = file(player);
            synchronized (f) {
                Map<String, Object> values = f.data.computeIfAbsent(ns, k -> new TreeMap<>());
                Object old = v == null ? values.remove(key) : values.put(key, v);
                if (!java.util.Objects.equals(old, v)) f.dirty = true;
            }
        }

        @Override
        public long increment(UUID player, String key, long delta) {
            Ids.requireKey(key, "player-data key");
            PlayerFile f = file(player);
            synchronized (f) {
                Map<String, Object> values = f.data.computeIfAbsent(ns, k -> new TreeMap<>());
                Object old = values.get(key);
                long base = old instanceof Number n ? n.longValue() : 0;
                long now = base + delta;
                values.put(key, now);
                f.dirty = true;
                return now;
            }
        }

        @Override
        public Set<String> keys(UUID player) {
            PlayerFile f = file(player);
            synchronized (f) {
                Map<String, Object> values = f.data.get(ns);
                return values == null ? Set.of() : Set.copyOf(values.keySet());
            }
        }

        @Override
        public void clear(UUID player) {
            PlayerFile f = file(player);
            synchronized (f) {
                Map<String, Object> values = f.data.remove(ns);
                if (values != null && !values.isEmpty()) f.dirty = true;
            }
        }
    }
}
