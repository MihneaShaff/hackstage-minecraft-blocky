package ro.nibiru.shop;

import org.bukkit.entity.Player;
import ro.nibiru.core.api.points.PointsBank;
import ro.nibiru.shop.Book.Order;
import ro.nibiru.shop.Book.State;
import ro.nibiru.shop.Shelf.Item;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

/**
 * Takes points for things. The order of events is always: write down what the player gets, take the points, mark it paid.
 * Whatever is cut off in between is finished by {@link #settle} with the same order id, which {@link PointsBank} never
 * charges twice. Everything runs on the main thread, so two clicks are handled one after the other.
 */
final class Till {

    enum Answer { DONE, POOR, OWNED, SOLD_OUT, LIMIT, BUSY, DISK, CLOSED }

    record Sale(Answer answer, Order order) {
    }

    private final Book book;
    private final Supplier<Shelf> shelf;
    private final Supplier<PointsBank> bank;
    private final Supplier<Instant> now;
    private final Supplier<LocalDate> today;
    private final RandomGenerator random;
    private final Logger log;

    /** {@code bank} gives null while there is none. */
    Till(Book book, Supplier<Shelf> shelf, Supplier<PointsBank> bank, Supplier<Instant> now, Supplier<LocalDate> today, RandomGenerator random, Logger log) {
        this.book = book;
        this.shelf = shelf;
        this.bank = bank;
        this.now = now;
        this.today = today;
        this.random = random;
        this.log = log;
    }

    int left(Item limited) {
        return Math.max(0, shelf.get().dropStock() - book.sold(limited.id(), today.get()));
    }

    boolean soldOut(Wheel.Segment s) {
        return s.dailyStock() > 0 && book.given(s.id(), today.get()) >= s.dailyStock();
    }

    int spinsLeft(UUID player) {
        return Math.max(0, shelf.get().wheel().dailySpins() - book.spins(player, today.get()));
    }

    Sale buy(Player player, Item item) {
        if (book.owns(player.getUniqueId(), item.id())) return new Sale(Answer.OWNED, null);
        if (item.limited() && (shelf.get().drop(today.get()) != item || left(item) == 0)) return new Sale(Answer.SOLD_OUT, null);
        return pay(player, order(player, null, item.name(), null, item.id(), item.price(), 0), "Shop: " + item.name());
    }

    /** Draws the prize. It belongs to the player as soon as this says DONE; the turning wheel only shows it. */
    Sale spin(Player player) {
        UUID id = player.getUniqueId();
        if (spinsLeft(id) == 0) return new Sale(Answer.LIMIT, null);
        Shelf s = shelf.get();
        Wheel.Segment won = s.wheel().segments().get(s.wheel().draw(random.nextInt(s.wheel().total()), this::soldOut));
        String title = won.label(), code = null, item = null;
        int back = won.points();
        if (won.discount() > 0) {
            title = "-" + won.discount() + "% la biletul NEBUNIRU";
            code = Codes.fresh(random, book::taken);
        } else if (won.merch()) {
            List<Item> fresh = s.items().values().stream().filter(i -> i.wheel() && !book.owns(id, i.id())).toList();
            if (fresh.isEmpty()) {
                back = Math.min(s.merchPoints(), s.wheel().price() - 1);
                title = back + " de puncte";
            } else {
                Item gift = fresh.get(random.nextInt(fresh.size()));
                item = gift.id();
                title = gift.name();
            }
        }
        return pay(player, order(player, won.id(), title, code, item, s.wheel().price(), back), "IRL Rewards");
    }

    private Order order(Player player, String prize, String title, String code, String item, int cost, int back) {
        return new Order("shop-" + UUID.randomUUID(), player.getUniqueId(), player.getName(), prize, title, code, item, cost, back, now.get(), today.get());
    }

    private Sale pay(Player player, Order order, String reason) {
        PointsBank bank = this.bank.get();
        if (bank == null) return new Sale(Answer.CLOSED, null);
        if (bank.balance(player.getUniqueId()) < order.cost) return new Sale(Answer.POOR, null);
        try {
            book.open(order);
        } catch (IOException e) {
            log.log(Level.SEVERE, "Shop: could not write the order of " + player.getName() + ", no points taken", e);
            return new Sale(Answer.DISK, null);
        }
        return charge(bank, player, order, reason) ? new Sale(Answer.DONE, order) : new Sale(Answer.POOR, null);
    }

    private boolean charge(PointsBank bank, Player player, Order order, String reason) {
        if (bank.spend(player, order.cost, order.id, reason)) {
            book.paid(order);
            return true;
        }
        book.cancelled(order);
        return false;
    }

    /** Finishes what a crash cut off, and hands out points that could not go back while the player was away. */
    void settle(Player player, java.util.function.Predicate<Order> running) {
        PointsBank bank = this.bank.get();
        if (bank == null) return;
        for (Order o : List.copyOf(book.of(player.getUniqueId()))) {
            if (o.state == State.OPEN) charge(bank, player, o, o.title);
            if (!running.test(o)) back(player, o);
        }
    }

    /** Gives the points of the prize, once. */
    void back(Player player, Order o) {
        PointsBank bank = this.bank.get();
        if (bank == null || o.state != State.PAID || o.back == 0 || o.backPaid) return;
        try {
            book.back(o);
        } catch (IOException e) {
            log.log(Level.SEVERE, "Shop: " + o.back + " points for " + o.name + " wait until the disk works", e);
            return;
        }
        bank.refund(player, o.back, "IRL Rewards");
    }
}
