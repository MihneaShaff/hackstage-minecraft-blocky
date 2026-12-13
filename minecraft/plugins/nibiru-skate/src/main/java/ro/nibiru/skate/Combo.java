package ro.nibiru.skate;

import java.util.ArrayList;
import java.util.List;

/**
 * One chain of tricks. Every different trick adds one to the multiplier; doing the same one again pays half, then a
 * third. The score counts only after the rider has rolled away clean for {@link #GRACE} seconds; a bail loses it all.
 */
final class Combo {

    static final double GRACE = 1.1;
    static final int MAX_MULTIPLIER = 10;

    private final List<String> names = new ArrayList<>();
    private double points;
    private double calm;

    /** Adds a trick; {@code name} is what makes it different from the others (a 360 and a 540 are not the same). */
    void add(String name, double base) {
        points += base / (1 + names.stream().filter(name::equals).count());
        names.add(name);
        calm = 0;
    }

    /** Points for holding the last trick: grinds, manuals, grabs. */
    void hold(double more) {
        if (!names.isEmpty()) points += more;
    }

    /** Call with {@code rolling} true while on the wheels without a trick. Returns the banked score, or 0. */
    int tick(double dt, boolean rolling) {
        if (names.isEmpty()) return 0;
        calm = rolling ? calm + dt : 0;
        return calm >= GRACE ? bank() : 0;
    }

    int bank() {
        int total = score();
        clear();
        return total;
    }

    /** Throws the chain away and returns what it would have been worth. */
    int lose() {
        return bank();
    }

    private void clear() {
        names.clear();
        points = 0;
        calm = 0;
    }

    boolean empty() {
        return names.isEmpty();
    }

    int points() {
        return (int) Math.round(points / 10) * 10;
    }

    int multiplier() {
        return (int) Math.min(MAX_MULTIPLIER, names.stream().distinct().count());
    }

    int score() {
        return points() * multiplier();
    }

    /** The last tricks, newest at the end. */
    String text(int last) {
        int from = Math.max(0, names.size() - last);
        return (from > 0 ? "... " : "") + String.join(" + ", names.subList(from, names.size()));
    }
}
