package ro.nibiru.events.arena;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Shuffle without repeats: every item once before any comes again, and never the same one twice in a row. */
final class Deck<T> {

    private final List<T> items;
    private final Random random;
    private final List<T> left = new ArrayList<>();
    private T last;

    Deck(List<T> items, Random random) {
        this.items = List.copyOf(items);
        this.random = random;
    }

    /** Null when the deck holds nothing. */
    T next() {
        if (items.isEmpty()) return null;
        if (left.isEmpty()) {
            left.addAll(items);
            Collections.shuffle(left, random);
            if (left.size() > 1 && left.getFirst().equals(last)) Collections.swap(left, 0, left.size() - 1);
        }
        last = left.removeFirst();
        return last;
    }

    int size() {
        return items.size();
    }
}
