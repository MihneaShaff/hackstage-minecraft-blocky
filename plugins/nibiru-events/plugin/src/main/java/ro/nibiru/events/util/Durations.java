package ro.nibiru.events.util;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parsare de durate si momente din fisierele YAML.
 *
 * <p>Formate acceptate pentru durate (1 secunda = 20 tick-uri):
 * <ul>
 *   <li>{@code 12} sau {@code 12.5} - secunde</li>
 *   <li>{@code 1:23.5} - minute:secunde, ca timestamp-urile din piesa (pentru sincronizare cu muzica)</li>
 *   <li>{@code 1m30s}, {@code 2.5s}, {@code 500ms}, {@code 40t} (tick-uri), {@code 1h}</li>
 * </ul>
 */
public final class Durations {

    public static final int TICKS_PER_SECOND = 20;
    public static final long MILLIS_PER_TICK = 50L;

    private static final Pattern NUMBER = Pattern.compile("\\d+(\\.\\d+)?");
    private static final Pattern CLOCK = Pattern.compile("(\\d+):(\\d{1,2}(?:\\.\\d+)?)");
    private static final Pattern PART = Pattern.compile("(\\d+(?:\\.\\d+)?)(ms|t|s|m|h)");

    private Durations() {
    }

    public static int toTicks(Object raw) {
        return (int) Math.round(toMillis(raw) / MILLIS_PER_TICK);
    }

    /** Ca {@link #toTicks(Object)}, dar in milisecunde, fara rotunjire la tick (pentru sincronizarea pe muzica). */
    public static double toMillis(Object raw) {
        return parseTicks(raw) * MILLIS_PER_TICK;
    }

    private static double parseTicks(Object raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Durata lipsa");
        }
        if (raw instanceof Number n) {
            return n.doubleValue() * TICKS_PER_SECOND;
        }
        String text = String.valueOf(raw).trim().toLowerCase(Locale.ROOT).replace(" ", "");
        if (NUMBER.matcher(text).matches()) {
            return Double.parseDouble(text) * TICKS_PER_SECOND;
        }
        Matcher clock = CLOCK.matcher(text);
        if (clock.matches()) {
            double seconds = Integer.parseInt(clock.group(1)) * 60 + Double.parseDouble(clock.group(2));
            return seconds * TICKS_PER_SECOND;
        }
        Matcher part = PART.matcher(text);
        double ticks = 0;
        int position = 0;
        while (part.find()) {
            if (part.start() != position) {
                throw new IllegalArgumentException("Durata invalida: '" + raw + "'");
            }
            double value = Double.parseDouble(part.group(1));
            ticks += switch (part.group(2)) {
                case "ms" -> value / MILLIS_PER_TICK;
                case "t" -> value;
                case "s" -> value * TICKS_PER_SECOND;
                case "m" -> value * TICKS_PER_SECOND * 60;
                case "h" -> value * TICKS_PER_SECOND * 3600;
                default -> throw new IllegalStateException();
            };
            position = part.end();
        }
        if (position == 0 || position != text.length()) {
            throw new IllegalArgumentException("Durata invalida: '" + raw + "'");
        }
        return ticks;
    }

    public static Duration toDuration(Object raw) {
        return Duration.ofMillis(toTicks(raw) * MILLIS_PER_TICK);
    }

    public static Duration ticks(long ticks) {
        return Duration.ofMillis(ticks * MILLIS_PER_TICK);
    }

    /**
     * Moment absolut. Accepta ISO cu fus ({@code 2026-07-17T21:00:00+03:00}, {@code ...Z})
     * sau ora locala ({@code 2026-07-17T21:00}), interpretata in fusul din config.
     */
    public static Instant toInstant(String raw, ZoneId zone) {
        String text = raw.trim();
        try {
            return OffsetDateTime.parse(text).toInstant();
        } catch (DateTimeParseException ignored) {
            // incercam ora locala
        }
        try {
            return Instant.parse(text);
        } catch (DateTimeParseException ignored) {
            // incercam ora locala
        }
        return LocalDateTime.parse(text).atZone(zone).toInstant();
    }

    /** Formateaza un numar de secunde ca {@code 4:05} pentru countdown-uri. */
    public static String clock(long totalSeconds) {
        long seconds = Math.max(0, totalSeconds);
        if (seconds >= 3600) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60);
        }
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}
