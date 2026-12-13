package ro.nibiru.food;

import java.util.List;
import java.util.UUID;

/** One paid order, from the kiosk to the cleared table. {@code player} is null for an NPC guest. */
final class Order {

    enum Step { COOKING, READY, SERVING, SERVED, CLEARING, CLOSED }

    /** Where the number is: on the stand, in the player's hand, on a table, or not needed any more. */
    enum Locator { STAND, HAND, TABLE, GONE }

    record Line(Menu.Dish dish, List<Menu.Extra> extras, int price) {}

    final int number;
    final Menu.Restaurant at;
    final UUID player;
    final String name;
    final List<Line> lines;
    final int price;
    final boolean free;
    final double placedAt, readyAt;

    private Step step = Step.COOKING;
    Locator locator = Locator.STAND;
    Layout.Table table;
    int seat;
    /** Dishes already taken from the table, and dishes really eaten. */
    int taken, eaten;
    double servedAt, readySince, awaySince, doneAt;

    Order(int number, Menu.Restaurant at, UUID player, String name, List<Line> lines, int price, boolean free,
          double placedAt, double readyAt) {
        this.number = number;
        this.at = at;
        this.player = player;
        this.name = name;
        this.lines = List.copyOf(lines);
        this.price = price;
        this.free = free;
        this.placedAt = placedAt;
        this.readyAt = readyAt;
    }

    Step step() {
        return step;
    }

    /** Paid, and the food has not reached anybody yet: a problem now means a refund. */
    boolean owed() {
        return step == Step.COOKING || step == Step.READY || step == Step.SERVING;
    }

    /** Keeps its player from ordering again: not once everything is eaten or the table is being cleared. */
    boolean open() {
        return owed() || step == Step.SERVED && eaten < lines.size();
    }

    boolean closed() {
        return step == Step.CLOSED;
    }

    static boolean allowed(Step from, Step to) {
        return switch (from) {
            case COOKING -> to == Step.READY || to == Step.CLOSED;
            case READY -> to == Step.SERVING || to == Step.SERVED || to == Step.CLOSED;
            case SERVING -> to == Step.READY || to == Step.SERVED || to == Step.CLOSED;
            case SERVED -> to == Step.CLEARING || to == Step.CLOSED;
            case CLEARING -> to == Step.CLOSED;
            case CLOSED -> false;
        };
    }

    /** False, and nothing changes, when the step makes no sense any more (the order was cancelled meanwhile). */
    boolean to(Step next) {
        if (!allowed(step, next)) return false;
        step = next;
        return true;
    }

    /** 0 to 1 while it cooks. */
    double cooked(double now) {
        return Math.clamp((now - placedAt) / Math.max(.1, readyAt - placedAt), 0, 1);
    }
}
