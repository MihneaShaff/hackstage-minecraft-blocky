package ro.nibiru.food;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.menu.MenuButton;
import ro.nibiru.core.api.menu.MenuCard;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.menu.Menus;

/** What the kiosk shows: dishes, one dish with extras, the tray. A basket lives until it is paid or the player leaves. */
final class OrderMenu {

    private static final class Basket {
        final Place place;
        final Location kiosk;
        /** One payment: paying twice with the same id is the same payment. */
        final String payment = UUID.randomUUID().toString();
        final List<Order.Line> lines = new ArrayList<>();

        Basket(Place place, Location kiosk) {
            this.place = place;
            this.kiosk = kiosk;
        }

        int total() {
            return lines.stream().mapToInt(Order.Line::price).sum();
        }
    }

    private final FoodModule m;
    private final DialogMenus dialogs;
    private final Map<UUID, Basket> baskets = new HashMap<>();

    OrderMenu(FoodModule m) {
        this.m = m;
        dialogs = new DialogMenus(m.plugin());
    }

    private Menus menus() {
        return Menus.find().orElse(dialogs);
    }

    void open(Player p, Place place, Location kiosk) {
        var old = baskets.get(p.getUniqueId());
        if (old == null || old.place != place) baskets.put(p.getUniqueId(), new Basket(place, kiosk));
        dishes(p);
    }

    void forget(Player p) {
        baskets.remove(p.getUniqueId());
        dialogs.forget(p);
    }

    void closeAll() {
        for (UUID id : List.copyOf(baskets.keySet())) {
            var p = org.bukkit.Bukkit.getPlayer(id);
            if (p != null) close(p);
        }
        baskets.clear();
    }

    private void close(Player p) {
        var menus = menus();
        if (menus.page(p).filter(id -> id.startsWith("food10-")).isPresent()) menus.close(p);
    }

    private static Component t(String text, Object... holes) {
        return Look.mm(Look.fill(text, holes));
    }

    private static MenuButton button(String text, java.util.function.Consumer<Player> click) {
        return new MenuButton(Look.mm(text), click);
    }

    private void dishes(Player p) {
        Basket b = baskets.get(p.getUniqueId());
        if (b == null) return;
        var r = b.place.r;
        var special = r.special(m.day());
        var cards = new ArrayList<MenuCard>();
        var sorted = new ArrayList<>(r.dishes());
        sorted.remove(special);
        sorted.addFirst(special);
        for (var d : sorted) {
            int price = m.menu().price(d, List.of(), d == special);
            cards.add(new MenuCard("food_" + d.id(), t("{n}", "n", d.name()), t("{t}", "t", d.text()),
                    t(d == special ? "<gold>-{o}%</gold> <yellow>{p}</yellow>" : "<yellow>{p}</yellow>", "o", m.menu().settings().discount(), "p", price),
                    true, q -> dish(q, d, new ArrayList<>())));
        }
        var buttons = new ArrayList<MenuButton>();
        if (!b.lines.isEmpty()) {
            buttons.add(button("<green>Plateste " + b.total() + "</green>", this::pay));
            buttons.add(button("Tava (" + b.lines.size() + ")", this::tray));
        }
        int free = m.freeMenus(p);
        menus().open(p, new MenuPage("food10-" + r.id().replace('.', '-'), t("<{c}><b>{n}</b>", "c", r.color(), "n", r.name()),
                t("<gray>{t}</gray>  <white>{b} {u}</white>  " + (free > 0 ? "<gold>Ai {f} meniu gratis!</gold>" : "<gray>Card {s}/{of}</gray>"),
                        "t", r.text(), "b", m.balance(p), "u", m.unit(), "f", free, "s", m.stamps(p), "of", m.menu().settings().stamps()),
                cards, buttons, this::close));
    }

    private void dish(Player p, Menu.Dish d, List<Menu.Extra> chosen) {
        Basket b = baskets.get(p.getUniqueId());
        if (b == null) return;
        boolean special = d == b.place.r.special(m.day());
        var cards = new ArrayList<MenuCard>();
        for (var e : d.extras()) {
            boolean on = chosen.contains(e);
            cards.add(new MenuCard(on ? "check" : "food", t(on ? "<green>{n}</green>" : "{n}", "n", e.name()),
                    t("<gray>Efectul tine mai mult cu 5 secunde.</gray>"), t("<yellow>+{p}</yellow>", "p", e.price()), true, q -> {
                var next = new ArrayList<>(chosen);
                if (!next.remove(e)) next.add(e);
                dish(q, d, next);
            }));
        }
        int price = m.menu().price(d, chosen, special);
        menus().open(p, new MenuPage("food10-dish", t("<{c}><b>{n}</b>", "c", b.place.r.color(), "n", d.name()),
                t("<gray>{t}</gray>", "t", d.text()), cards,
                List.of(button("<green>Pune pe tava: " + price + "</green>", q -> {
                    if (b.lines.size() >= m.menu().settings().maxItems()) {
                        tray(q);
                        return;
                    }
                    b.lines.add(new Order.Line(d, List.copyOf(chosen), price));
                    q.playSound(q.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_HAT, .6f, 1.6f);
                    dishes(q);
                })), this::dishes));
    }

    private void tray(Player p) {
        Basket b = baskets.get(p.getUniqueId());
        if (b == null) return;
        if (b.lines.isEmpty()) {
            dishes(p);
            return;
        }
        var cards = new ArrayList<MenuCard>();
        for (var line : b.lines) cards.add(new MenuCard("food_" + line.dish().id(), t("{n}", "n", line.dish().name()),
                t("<gray>{e}</gray> <red>Click: scoate de pe tava</red>", "e", line.extras().isEmpty() ? "Simplu."
                        : "+ " + String.join(", ", line.extras().stream().map(Menu.Extra::name).toList())),
                t("<yellow>{p}</yellow>", "p", line.price()), true, q -> {
            b.lines.remove(line);
            tray(q);
        }));
        var buttons = new ArrayList<MenuButton>();
        buttons.add(button("<green>Plateste " + b.total() + "</green>", this::pay));
        if (m.freeMenus(p) > 0) buttons.add(button("<gold>Gratis cu cardul</gold>", q -> pay(q, true)));
        if (b.lines.size() < m.menu().settings().maxItems()) buttons.add(button("Mai vreau ceva", this::dishes));
        menus().open(p, new MenuPage("food10-tray", t("<b>Tava ta</b>"), t("<white>Total: <yellow>{t} {u}</yellow></white>  <gray>Ai {b}.</gray>",
                "t", b.total(), "u", m.unit(), "b", m.balance(p)), cards, buttons, this::dishes));
    }

    private void pay(Player p) {
        pay(p, false);
    }

    private void pay(Player p, boolean free) {
        Basket b = baskets.get(p.getUniqueId());
        if (b == null || b.lines.isEmpty()) return;
        if (p.getWorld() != b.kiosk.getWorld() || p.getLocation().distanceSquared(b.kiosk) > 49) {
            close(p);
            m.tell(p, b.place.r, "too_far");
            return;
        }
        if (m.pay(p, b.place, b.lines, b.total(), free, b.payment)) baskets.remove(p.getUniqueId());
        close(p);
    }
}
