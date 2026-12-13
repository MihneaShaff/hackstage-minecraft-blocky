package ro.nibiru.shop;

import org.bukkit.entity.Player;
import ro.nibiru.core.api.reward.Reward;
import ro.nibiru.core.api.reward.Rewards;
import ro.nibiru.shop.Book.Order;
import ro.nibiru.shop.Book.State;
import ro.nibiru.shop.Shelf.Item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** {@link Rewards}: what the book, other modules and the website wheel gave a player, in one list. */
final class Owned implements Rewards {

    private final Book book;
    private final WebWins web;
    private final Supplier<Shelf> shelf;
    private final Predicate<Order> turning;
    private final Map<String, Consumer<Player>> uses = new HashMap<>();

    /** {@code turning}: spins whose prize is still a secret. */
    Owned(Book book, WebWins web, Supplier<Shelf> shelf, Predicate<Order> turning) {
        this.book = book;
        this.web = web;
        this.shelf = shelf;
        this.turning = turning;
    }

    @Override
    public void grant(Player player, Reward reward) {
        if (!book.grant(player.getUniqueId(), player.getName(), reward)) return;
        Say.chat(player, "<white>Ai primit <#ffd05a>" + Say.safe(reward.title()) + "</#ffd05a>. <click:run_command:'/inventar'><hover:show_text:'Deschide'><u>/inventar</u></hover></click>");
        Say.sound(player, "entity.player.levelup", 0.6f, 1.4f);
    }

    @Override
    public List<Reward> of(UUID player) {
        List<Reward> all = new ArrayList<>(web.of(player));
        book.grants(player).forEach(g -> all.add(g.reward()));
        for (Order o : book.of(player)) if (o.state == State.PAID && !turning.test(o)) reward(o).ifPresent(all::add);
        all.sort(Comparator.comparing(Reward::at).reversed());
        return all;
    }

    /** Empty for spins that gave points or nothing. */
    Optional<Reward> reward(Order o) {
        String source = o.spin() ? "IRL Rewards" : "NEBUNIRU Shop";
        if (o.code != null) return Optional.of(new Reward(o.id, Reward.Kind.VOUCHER, o.title, "Castigat la " + source + ".", o.code, "shop_" + o.prize, source, o.at));
        if (o.item == null) return Optional.empty();
        Item item = shelf.get().items().get(o.item);
        String id = Shelf.PREFIX + o.item;
        return Optional.of(new Reward(id, Reward.Kind.MERCH, o.title, item == null ? "" : item.text(), null, id, source, o.at));
    }

    @Override
    public boolean has(UUID player, String rewardId) {
        return of(player).stream().anyMatch(r -> r.id().equals(rewardId));
    }

    @Override
    public void onUse(String rewardId, Consumer<Player> use) {
        uses.put(rewardId, use);
    }

    Optional<Consumer<Player>> use(String rewardId) {
        return Optional.ofNullable(uses.get(rewardId));
    }
}
