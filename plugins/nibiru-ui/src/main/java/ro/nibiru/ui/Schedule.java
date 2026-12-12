package ro.nibiru.ui;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Turns the programme into concrete time slots and applies the organisers' live changes. Plain time arithmetic on
 * {@link Instant}s: no Bukkit and no ticks, so a lagging server still shows the right times.
 */
final class Schedule {

    /**
     * {@code daily} repeats every day, {@code once} runs a single time; exactly one is set. {@code stage} is the
     * NibiruEvents show that starts with it, or null.
     */
    record Show(String id, Words title, Words about, String place, String icon, LocalTime daily, LocalDateTime once, Duration length, String stage) {
    }

    /** One run of a show. {@code planned} is the start from the file and stays the same when organisers move it. */
    record Slot(Show show, Instant planned, Instant start, Instant end) {
        boolean live(Instant now) {
            return !now.isBefore(start) && now.isBefore(end);
        }

        boolean changed() {
            return !start.equals(planned) || !end.equals(planned.plus(show.length));
        }

        String changeKey() {
            return show.id + "@" + planned.getEpochSecond();
        }
    }

    record Change(Instant start, Instant end) {
    }

    private static final Duration DAY = Duration.ofDays(1);

    private final Map<String, Show> shows = new LinkedHashMap<>();
    private final Map<String, Change> changes = new LinkedHashMap<>();
    private final ZoneId zone;

    Schedule(Collection<Show> shows, ZoneId zone) {
        for (Show s : shows) this.shows.put(s.id, s);
        this.zone = zone;
    }

    Map<String, Change> changes() {
        return changes;
    }

    Optional<Show> show(String id) {
        return Optional.ofNullable(shows.get(id));
    }

    /** Slots that overlap {@code [from, to)}, by start time. */
    List<Slot> between(Instant from, Instant to) {
        Map<String, Slot> out = new LinkedHashMap<>();
        for (Show s : shows.values()) {
            if (s.once != null) add(out, s, s.once.atZone(zone).toInstant());
            else {
                // One day of margin on both sides covers shows past midnight and moved ones.
                LocalDate last = to.atZone(zone).toLocalDate().plusDays(1);
                for (LocalDate d = from.atZone(zone).toLocalDate().minusDays(1); !d.isAfter(last); d = d.plusDays(1)) {
                    add(out, s, d.atTime(s.daily).atZone(zone).toInstant());
                }
            }
        }
        // Extra runs started by hand have a planned time that isn't in the file.
        changes.forEach((key, change) -> {
            int at = key.lastIndexOf('@');
            Show s = shows.get(key.substring(0, at));
            if (s != null) add(out, s, Instant.ofEpochSecond(Long.parseLong(key.substring(at + 1))));
        });
        List<Slot> slots = new ArrayList<>(out.values());
        slots.removeIf(s -> !s.end.isAfter(from) || !s.start.isBefore(to));
        slots.sort(Comparator.comparing(Slot::start).thenComparing(s -> s.show.id));
        return slots;
    }

    private void add(Map<String, Slot> out, Show s, Instant planned) {
        Slot slot = new Slot(s, planned, planned, planned.plus(s.length));
        Change c = changes.get(slot.changeKey());
        out.put(slot.changeKey(), c == null ? slot : new Slot(s, planned, c.start, c.end));
    }

    List<Slot> live(Instant now) {
        return between(now, now.plusMillis(1));
    }

    /** Live now, then what starts in the next 24 hours. */
    List<Slot> today(Instant now) {
        return between(now, now.plus(DAY));
    }

    Optional<Slot> next(Instant now) {
        return between(now, now.plus(DAY.multipliedBy(30))).stream().filter(s -> s.start.isAfter(now)).findFirst();
    }

    /** The live or next run of one show. */
    Optional<Slot> current(String showId, Instant now) {
        return between(now, now.plus(DAY.multipliedBy(30))).stream().filter(s -> s.show.id.equals(showId)).findFirst();
    }

    /** Slots whose start, shifted earlier by {@code lead}, falls in {@code (from, to]}. */
    List<Slot> starting(Instant from, Instant to, Duration lead) {
        return between(from, to.plus(lead).plusMillis(1)).stream().filter(s -> {
            Instant at = s.start.minus(lead);
            return at.isAfter(from) && !at.isAfter(to);
        }).toList();
    }

    // ------------------------------------------------------------------ organisers

    /** Starts the next run now. A run planned more than 12 hours away stays put and an extra one starts instead. */
    boolean startNow(String showId, Instant now) {
        Show show = shows.get(showId);
        if (show == null) return false;
        Slot slot = current(showId, now).orElse(null);
        if (slot != null && slot.live(now)) return false;
        Instant at = Instant.ofEpochSecond(now.getEpochSecond());
        boolean extra = slot == null || Duration.between(now, slot.start).compareTo(Duration.ofHours(12)) > 0;
        Instant planned = extra ? at : slot.planned;
        changes.put(showId + "@" + planned.getEpochSecond(), new Change(at, at.plus(show.length)));
        return true;
    }

    boolean stopNow(String showId, Instant now) {
        Slot slot = current(showId, now).filter(s -> s.live(now)).orElse(null);
        if (slot == null) return false;
        changes.put(slot.changeKey(), new Change(slot.start, now));
        return true;
    }

    /** Moves a show that hasn't started; a live one keeps its start and ends earlier or later. */
    boolean shift(String showId, Duration by, Instant now) {
        Slot slot = current(showId, now).orElse(null);
        if (slot == null) return false;
        Instant start = slot.live(now) ? slot.start : slot.start.plus(by), end = slot.end.plus(by);
        if (!end.isAfter(start)) return false;
        changes.put(slot.changeKey(), new Change(start, end));
        return true;
    }

    boolean reset(String showId) {
        return changes.keySet().removeIf(k -> k.startsWith(showId + "@"));
    }

    void forgetOld(Instant now) {
        changes.keySet().removeIf(k -> Instant.ofEpochSecond(Long.parseLong(k.substring(k.lastIndexOf('@') + 1)))
                .isBefore(now.minus(DAY.multipliedBy(3))));
    }
}
