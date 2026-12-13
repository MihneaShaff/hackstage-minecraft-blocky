package ro.nibiru.shop;

import java.util.List;
import java.util.function.Predicate;

/** The ten segments, clockwise from the pointer, and the draw. The odds on the page are the odds used here. */
record Wheel(List<Segment> segments, int price, int dailySpins, String fallback) {

    /**
     * {@code discount} above 0 gives a code, {@code points} gives points back, {@code merch} gives something to wear,
     * {@code again} a free spin straight away.
     */
    record Segment(String id, String label, String text, String art, int weight, int discount, int points, boolean merch, boolean again, int dailyStock) {
        boolean wins() {
            return discount > 0 || points > 0 || merch;
        }
    }

    /** Free spins in a row at most; the last one can't land on "again". */
    static final int MAX_AGAIN = 4;

    Wheel {
        segments = List.copyOf(segments);
        if (segments.size() != 10) throw new IllegalArgumentException("wheel.segments needs 10 entries, like the wheel model");
        if (segments.stream().map(Segment::id).distinct().count() != 10) throw new IllegalArgumentException("wheel.segments: ids must differ");
        if (segments.stream().anyMatch(s -> s.weight < 0)) throw new IllegalArgumentException("wheel.segments: negative weight");
        Segment back = segments.stream().filter(s -> s.id.equals(fallback)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("wheel.fallback is not a segment: " + fallback));
        if (back.again) throw new IllegalArgumentException("wheel.fallback can't be a free spin");
        if (back.dailyStock > 0 || back.weight == 0) throw new IllegalArgumentException("wheel.fallback must have no daily stock and some weight");
        if (price < 1 || dailySpins < 1) throw new IllegalArgumentException("wheel.price and wheel.daily-spins start at 1");
        if (segments.stream().anyMatch(s -> s.points >= price)) throw new IllegalArgumentException("a spin may not give back its price or more");
    }

    int total() {
        return segments.stream().mapToInt(Segment::weight).sum();
    }

    /** Weight right now: a prize with no stock left gives its chance to the fallback. */
    int weight(int index, Predicate<Segment> soldOut) {
        Segment s = segments.get(index);
        if (!s.id.equals(fallback)) return soldOut.test(s) ? 0 : s.weight;
        return s.weight + segments.stream().filter(o -> !o.id.equals(fallback) && soldOut.test(o)).mapToInt(Segment::weight).sum();
    }

    /** {@code roll}: 0 (included) to {@link #total()} (excluded). */
    int draw(int roll, Predicate<Segment> soldOut) {
        for (int i = 0; i < segments.size(); i++) {
            roll -= weight(i, soldOut);
            if (roll < 0) return i;
        }
        throw new IllegalArgumentException("roll is not below the total");
    }

    /** Position of a segment, for the prize id an order keeps. */
    int index(String id) {
        for (int i = 0; i < segments.size(); i++) if (segments.get(i).id.equals(id)) return i;
        throw new IllegalArgumentException("not a wheel segment: " + id);
    }

    /**
     * What a player gets, named so that it starts with the word painted on its segment: the wheel, the menu, the chat,
     * /inventar and the journal all say the same thing.
     */
    static String title(Segment s, String gift, int back) {
        if (s.discount > 0) return s.label + " la bilet";
        if (s.merch) return s.label + ": " + (gift != null ? gift : "+" + back + " puncte");
        if (s.points > 0) return s.label + ": +" + back;
        if (s.again) return s.label + ": rotire gratuita";
        return s.label;
    }

    /**
     * Rotation of the model's bone {@code disc} around its local Z for a clockwise turn as seen from the front. Measured in
     * the client (BetterModel 3.9, 26.4 and 26.3 through ViaBackwards): a positive {@code rotateZ} turns the disc
     * counterclockwise for someone in front of it, so clockwise is negative. The sign was wrong in 0.1.0, which showed the
     * mirror image of the prize (segment n stopped on segment 10 - n).
     */
    static float boneRadians(double clockwise) {
        return (float) -Math.toRadians(clockwise);
    }

    /** Back from the bone's rotation to the clockwise degrees a viewer sees: what the test checks the pose against. */
    static double seenClockwise(float boneRadians) {
        return -Math.toDegrees(boneRadians);
    }

    /** Clockwise degrees the disc turns from {@code from} (0 = segment 0 under the pointer) to rest on {@code index}. */
    static double turn(double from, int index, int rounds, double offCentre) {
        double to = 360 - 36 * index + offCentre;
        return rounds * 360 + ((to - from) % 360 + 360) % 360;
    }

    /** Which segment is under the pointer when the disc has turned {@code angle} degrees clockwise. */
    static int under(double angle) {
        return (int) Math.floorMod(Math.round(-angle / 36), 10L);
    }
}
