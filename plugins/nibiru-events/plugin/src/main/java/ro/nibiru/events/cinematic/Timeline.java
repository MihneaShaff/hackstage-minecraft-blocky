package ro.nibiru.events.cinematic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * When things happen in a cinematic: shot boundaries, and a cursor that hands out the timed items (texts, actions)
 * that became due since the last tick. Time is seconds since the start, read from the clock, so a slow server
 * fires late items on the next tick instead of skipping or drifting. Plain numbers, no Bukkit.
 */
public final class Timeline<T> {

    /** An item due {@code at} seconds after the start, in shot {@code shot} (0-based). */
    public record Entry<T>(double at, int shot, T item) {
    }

    private final List<Entry<T>> entries;
    private int cursor;

    public Timeline(List<Entry<T>> entries) {
        List<Entry<T>> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparingDouble(Entry::at)); // stable: same time keeps file order
        this.entries = List.copyOf(sorted);
    }

    /** Every item with {@code at <= now} not handed out yet, in time order. */
    public List<Entry<T>> due(double now) {
        List<Entry<T>> out = new ArrayList<>();
        while (cursor < entries.size() && entries.get(cursor).at() <= now) {
            out.add(entries.get(cursor++));
        }
        return out;
    }

    public int remaining() {
        return entries.size() - cursor;
    }

    // ------------------------------------------------------------------ shots

    /** Start time of each shot, plus the total length as the last element. */
    public static double[] starts(double[] durations) {
        double[] out = new double[durations.length + 1];
        for (int i = 0; i < durations.length; i++) {
            out[i + 1] = out[i] + durations[i];
        }
        return out;
    }

    /** The shot playing at {@code seconds} ({@code starts} from {@link #starts}); -1 once everything is over. */
    public static int shotAt(double[] starts, double seconds) {
        int shots = starts.length - 1;
        if (seconds >= starts[shots]) {
            return -1;
        }
        for (int i = shots - 1; i >= 0; i--) {
            if (seconds >= starts[i]) {
                return i;
            }
        }
        return 0;
    }
}
