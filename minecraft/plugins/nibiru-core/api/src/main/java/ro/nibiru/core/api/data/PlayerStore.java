package ro.nibiru.core.api.data;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * One module's slice of player data. Keys follow {@link ro.nibiru.core.api.Ids#isValidKey} (dots allowed:
 * {@code stats.shows_seen}). Values: String, Integer/Long, Double, Boolean or List of String. Safe from any thread;
 * changes are saved asynchronously by the core (and on quit and shutdown).
 */
public interface PlayerStore {

    /** The namespace, usually the module id. */
    String namespace();

    Optional<Object> get(UUID player, String key);

    default String getString(UUID player, String key, String def) {
        return get(player, key).map(String::valueOf).orElse(def);
    }

    default long getLong(UUID player, String key, long def) {
        return get(player, key).map(v -> v instanceof Number n ? n.longValue() : parseLong(v, def)).orElse(def);
    }

    default int getInt(UUID player, String key, int def) {
        return (int) getLong(player, key, def);
    }

    default double getDouble(UUID player, String key, double def) {
        return get(player, key).map(v -> v instanceof Number n ? n.doubleValue() : parseDouble(v, def)).orElse(def);
    }

    default boolean getBoolean(UUID player, String key, boolean def) {
        return get(player, key).map(v -> v instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(v))).orElse(def);
    }

    @SuppressWarnings("unchecked")
    default List<String> getStringList(UUID player, String key) {
        return get(player, key).map(v -> v instanceof List<?> l ? l.stream().map(String::valueOf).toList() : List.<String>of())
                .orElse(List.of());
    }

    /**
     * Sets a value ({@code null} removes it).
     *
     * @throws IllegalArgumentException for an invalid key or an unsupported value type
     */
    void set(UUID player, String key, Object value);

    /** Adds {@code delta} to a numeric value (missing = 0) and returns the new value. */
    long increment(UUID player, String key, long delta);

    default boolean remove(UUID player, String key) {
        boolean had = get(player, key).isPresent();
        set(player, key, null);
        return had;
    }

    /** Keys this namespace holds for the player. */
    Set<String> keys(UUID player);

    /** Removes all of this namespace's data for the player. */
    void clear(UUID player);

    private static long parseLong(Object v, long def) {
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static double parseDouble(Object v, double def) {
        try {
            return Double.parseDouble(String.valueOf(v));
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
