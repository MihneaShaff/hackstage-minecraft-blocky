package ro.nibiru.circus;

import java.time.LocalDate;

/** How much a game may still pay today, kept as one text per player and game: {@code 2026-12-13 12}. */
final class Daily {

    private Daily() {
    }

    static int used(String saved, LocalDate today) {
        String[] parts = saved == null ? new String[0] : saved.split(" ");
        if (parts.length != 2 || !parts[0].equals(today.toString())) return 0;
        try {
            return Math.max(0, Integer.parseInt(parts[1]));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** What may be paid of {@code wanted} without going over {@code limit} today. */
    static int allowed(String saved, LocalDate today, int wanted, int limit) {
        return Math.clamp(limit - used(saved, today), 0, Math.max(0, wanted));
    }

    static String after(String saved, LocalDate today, int paid) {
        return today + " " + (used(saved, today) + Math.max(0, paid));
    }
}
