package ro.nibiru.core.api;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Stable ids for points, zones, brands, modules and player-data namespaces.
 *
 * <p>An id is 1–64 characters of {@code a-z}, {@code 0-9}, {@code -} and {@code _}, starting and ending with a letter
 * or digit: {@code beach-please}, {@code food_court}, {@code arena}. YAML files reference ids, so they never change
 * case or spelling behind your back: validation rejects, it does not silently rewrite (use {@link #normalize} for
 * user input).
 */
public final class Ids {

    public static final int MAX_LENGTH = 64;
    private static final Pattern ID = Pattern.compile("[a-z0-9](?:[a-z0-9_-]{0,62}[a-z0-9])?");
    /** Telemetry event names and player-data keys may also use dots: {@code events.show_start}. */
    private static final Pattern KEY = Pattern.compile("[a-z0-9](?:[a-z0-9_.-]{0,126}[a-z0-9])?");

    private Ids() {
    }

    /** True if {@code id} is a valid stable id. */
    public static boolean isValid(String id) {
        return id != null && ID.matcher(id).matches();
    }

    /**
     * Returns {@code id} if valid, otherwise throws.
     *
     * @param what what the id names, for the error message ("zone", "brand"…)
     * @throws IllegalArgumentException if the id is invalid
     */
    public static String require(String id, String what) {
        if (!isValid(id)) {
            throw new IllegalArgumentException("Invalid " + what + " id '" + id
                    + "': use 1-64 chars of a-z, 0-9, '-' or '_', starting and ending with a letter or digit");
        }
        return id;
    }

    /** User input to id: trims and lower-cases, then validates. Empty if still invalid. */
    public static Optional<String> normalize(String raw) {
        if (raw == null) return Optional.empty();
        String id = raw.trim().toLowerCase(Locale.ROOT);
        return isValid(id) ? Optional.of(id) : Optional.empty();
    }

    /**
     * Best-effort conversion of free text to an id: lower-case, runs of other characters become {@code -}, leading
     * and trailing separators dropped, cut to {@link #MAX_LENGTH}. Returns an empty string if nothing usable is left.
     */
    public static String slugify(String raw) {
        if (raw == null) return "";
        String s = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]+", "-").replaceAll("-{2,}", "-");
        s = s.replaceAll("^[-_]+|[-_]+$", "");
        if (s.length() > MAX_LENGTH) s = s.substring(0, MAX_LENGTH).replaceAll("[-_]+$", "");
        return s;
    }

    /** True if {@code key} is a valid telemetry event name or player-data key (an id that may also contain dots). */
    public static boolean isValidKey(String key) {
        return key != null && KEY.matcher(key).matches();
    }

    /** Returns {@code key} if valid, otherwise throws. */
    public static String requireKey(String key, String what) {
        if (!isValidKey(key)) {
            throw new IllegalArgumentException("Invalid " + what + " '" + key
                    + "': use 1-128 chars of a-z, 0-9, '.', '-' or '_', starting and ending with a letter or digit");
        }
        return key;
    }
}
