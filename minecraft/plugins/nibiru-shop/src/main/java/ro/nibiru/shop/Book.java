package ro.nibiru.shop;

import com.google.gson.JsonObject;
import ro.nibiru.core.api.reward.Reward;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Who bought, won and used what. The state is the sum of the {@link Journal}; every change is a line in it first. */
final class Book {

    enum State { OPEN, PAID, CANCELLED }

    /**
     * One purchase. A spin has a {@code prize} (segment id); {@code item} is the merch it gives, {@code code} the voucher,
     * {@code back} the points that go back. It is decided and on the disk before the points are taken.
     */
    static final class Order {
        final String id, name, prize, title, code, item;
        /** A free spin won by the spin {@code parent}: it costs nothing and follows its parent's fate. */
        String parent;
        final UUID player;
        final int cost, back;
        final Instant at;
        final LocalDate day;
        State state = State.OPEN;
        boolean seen, backPaid;

        Order(String id, UUID player, String name, String prize, String title, String code, String item, int cost, int back, Instant at, LocalDate day) {
            this.id = id;
            this.player = player;
            this.name = name;
            this.prize = prize;
            this.title = title;
            this.code = code;
            this.item = item;
            this.cost = cost;
            this.back = back;
            this.at = at;
            this.day = day;
        }

        boolean spin() {
            return prize != null;
        }

        boolean free() {
            return parent != null;
        }
    }

    record Used(String by, Instant at) {
    }

    record Grant(UUID player, String name, Reward reward) {
    }

    private final Journal journal;
    private final Map<String, Order> orders = new LinkedHashMap<>();
    private final Map<UUID, List<Order>> byPlayer = new HashMap<>();
    private final Map<String, Order> codes = new HashMap<>();
    private final Map<UUID, Map<String, Grant>> grants = new HashMap<>();
    private final Map<String, Used> used = new HashMap<>();

    Book(Journal journal) {
        this.journal = journal;
    }

    void load() throws IOException {
        journal.open(this::apply);
    }

    private void apply(JsonObject o) {
        switch (o.get("t").getAsString()) {
            case "order" -> {
                Order order = new Order(text(o, "id"), UUID.fromString(text(o, "player")), text(o, "name"), text(o, "prize"), text(o, "title"),
                        text(o, "code"), text(o, "item"), o.get("cost").getAsInt(), o.get("back").getAsInt(), Instant.parse(text(o, "at")), LocalDate.parse(text(o, "day")));
                order.parent = text(o, "parent");
                put(order);
            }
            case "paid" -> orders.get(text(o, "id")).state = State.PAID;
            case "cancelled" -> orders.get(text(o, "id")).state = State.CANCELLED;
            case "seen" -> orders.get(text(o, "id")).seen = true;
            case "back" -> orders.get(text(o, "id")).backPaid = true;
            case "grant" -> put(new Grant(UUID.fromString(text(o, "player")), text(o, "name"), new Reward(text(o, "id"), Reward.Kind.valueOf(text(o, "kind")),
                    text(o, "title"), text(o, "text"), text(o, "code"), text(o, "art"), text(o, "source"), Instant.parse(text(o, "at")))));
            case "used" -> used.put(text(o, "code"), new Used(text(o, "by"), Instant.parse(text(o, "at"))));
            default -> throw new IllegalArgumentException("unknown line");
        }
    }

    private static String text(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : null;
    }

    private void put(Order o) {
        if (orders.putIfAbsent(o.id, o) != null) return;
        byPlayer.computeIfAbsent(o.player, k -> new ArrayList<>()).add(o);
        if (o.code != null) codes.put(o.code, o);
    }

    private void put(Grant g) {
        grants.computeIfAbsent(g.player, k -> new LinkedHashMap<>()).putIfAbsent(g.reward.id(), g);
    }

    // ------------------------------------------------------------------ changes

    /** Writes the order down. When this throws nothing happened and no points may be taken. */
    void open(Order o) throws IOException {
        JsonObject line = line("order", o.id);
        line.addProperty("player", o.player.toString());
        line.addProperty("name", o.name);
        line.addProperty("prize", o.prize);
        line.addProperty("title", o.title);
        line.addProperty("code", o.code);
        line.addProperty("item", o.item);
        line.addProperty("cost", o.cost);
        line.addProperty("back", o.back);
        line.addProperty("at", o.at.toString());
        line.addProperty("day", o.day.toString());
        if (o.parent != null) line.addProperty("parent", o.parent);
        journal.write(line);
        put(o);
    }

    void paid(Order o) {
        o.state = State.PAID;
        journal.later(line("paid", o.id));
    }

    void cancelled(Order o) {
        o.state = State.CANCELLED;
        journal.later(line("cancelled", o.id));
    }

    void seen(Order o) {
        o.seen = true;
        journal.later(line("seen", o.id));
    }

    /** Before the points go back: if this throws they wait for the next time the player joins. */
    void back(Order o) throws IOException {
        journal.write(line("back", o.id));
        o.backPaid = true;
    }

    /** False if they already have it. */
    boolean grant(UUID player, String name, Reward r) {
        if (grants.getOrDefault(player, Map.of()).containsKey(r.id())) return false;
        JsonObject line = line("grant", r.id());
        line.addProperty("player", player.toString());
        line.addProperty("name", name);
        line.addProperty("kind", r.kind().name());
        line.addProperty("title", r.title());
        line.addProperty("text", r.text());
        line.addProperty("code", r.code());
        line.addProperty("art", r.art());
        line.addProperty("source", r.source());
        line.addProperty("at", r.at().toString());
        put(new Grant(player, name, r));
        journal.later(line);
        return true;
    }

    /** False if it was used before. */
    boolean use(String code, String by, Instant at) throws IOException {
        if (used.containsKey(code)) return false;
        JsonObject line = new JsonObject();
        line.addProperty("t", "used");
        line.addProperty("code", code);
        line.addProperty("by", by);
        line.addProperty("at", at.toString());
        journal.write(line);
        used.put(code, new Used(by, at));
        return true;
    }

    private static JsonObject line(String type, String id) {
        JsonObject o = new JsonObject();
        o.addProperty("t", type);
        o.addProperty("id", id);
        return o;
    }

    // ------------------------------------------------------------------ questions

    List<Order> of(UUID player) {
        return byPlayer.getOrDefault(player, List.of());
    }

    List<Grant> grants(UUID player) {
        return List.copyOf(grants.getOrDefault(player, Map.of()).values());
    }

    List<Grant> grants() {
        return grants.values().stream().flatMap(m -> m.values().stream()).toList();
    }

    List<Order> orders() {
        return List.copyOf(orders.values());
    }

    boolean owns(UUID player, String item) {
        return of(player).stream().anyMatch(o -> o.state != State.CANCELLED && item.equals(o.item))
                || grants.getOrDefault(player, Map.of()).containsKey(Shelf.PREFIX + item);
    }

    int spins(UUID player, LocalDate day) {
        return (int) of(player).stream().filter(o -> o.spin() && !o.free() && o.state != State.CANCELLED && o.day.equals(day)).count();
    }

    Order order(String id) {
        return orders.get(id);
    }

    int given(String prize, LocalDate day) {
        return (int) orders.values().stream().filter(o -> prize.equals(o.prize) && o.state != State.CANCELLED && o.day.equals(day)).count();
    }

    /** Bought, not won. */
    int sold(String item, LocalDate day) {
        return (int) orders.values().stream().filter(o -> !o.spin() && item.equals(o.item) && o.state != State.CANCELLED && o.day.equals(day)).count();
    }

    boolean taken(String code) {
        return codes.containsKey(code);
    }

    Optional<Order> code(String code) {
        return Optional.ofNullable(codes.get(code)).filter(o -> o.state == State.PAID);
    }

    Optional<Used> used(String code) {
        return Optional.ofNullable(used.get(code));
    }

    int waiting() {
        return journal.waiting();
    }
}
