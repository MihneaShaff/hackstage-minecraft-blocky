package ro.nibiru.ui;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.menu.Menus;
import ro.nibiru.core.api.points.PointsBank;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * {@link Menus}: pages that other plugins describe. A click comes back as {@code menu/<serial>-<what>}; the serial number
 * belongs to one opened page, so a late click on a window that was already replaced does nothing.
 */
final class ModuleMenus implements Menus {

    static final int PER_PAGE = 10;

    private static final class Open {
        final int serial;
        MenuPage page;
        int part;
        String balance;

        Open(int serial) {
            this.serial = serial;
        }
    }

    private final UiModule ui;
    private final Map<UUID, Open> open = new HashMap<>();
    private int lastSerial;

    ModuleMenus(UiModule ui) {
        this.ui = ui;
    }

    @Override
    public void open(Player player, MenuPage page) {
        Objects.requireNonNull(page, "page");
        if (!Bukkit.isPrimaryThread()) throw new IllegalStateException("Open menus on the main thread");
        if (!player.isOnline()) return;
        Open now = open.get(player.getUniqueId());
        if (now == null || !now.page.id().equals(page.id())) now = new Open(++lastSerial);
        now.page = page;
        now.part = Math.min(now.part, parts(page) - 1);
        draw(player, now);
        ui.opened(player, "module." + page.id());
    }

    @Override
    public void close(Player player) {
        ui.close(player);
    }

    @Override
    public Optional<String> page(Player player) {
        Open now = open.get(player.getUniqueId());
        return now != null ? Optional.of(now.page.id()) : Optional.ofNullable(ui.ownPage(player));
    }

    static int parts(MenuPage page) {
        return Math.max(1, (page.cards().size() + PER_PAGE - 1) / PER_PAGE);
    }

    private void draw(Player player, Open now) {
        now.balance = balance(player);
        ui.draw(player, now.page, now.part, now.serial, now.balance);
        open.put(player.getUniqueId(), now);        // after drawing: closing what was open before forgets the player
    }

    private static String balance(Player player) {
        return PointsBank.find().map(bank -> String.format(java.util.Locale.ROOT, "%,d", bank.balance(player.getUniqueId())).replace(',', ' ')
                + " " + bank.unit()).orElse(null);
    }

    boolean isOpen(Player player) {
        return open.containsKey(player.getUniqueId());
    }

    void forget(Player player) {
        open.remove(player.getUniqueId());
    }

    /** Once a second: the balance in the corner follows what the player earns while the page is open. */
    void refresh(Player player) {
        Open now = open.get(player.getUniqueId());
        if (now != null && ui.fullScreen(player) && !Objects.equals(now.balance, balance(player))) draw(player, now);
    }

    static Action action(int serial, String what) {
        return Action.of(Action.Verb.MENU, serial + "-" + what);
    }

    /** {@code <serial>-} then {@code back}, {@code next}, {@code prev}, {@code c<card>} or {@code b<button>}. */
    void click(Player player, String arg) {
        Open now = open.get(player.getUniqueId());
        int dash = arg.indexOf('-');
        if (now == null || dash < 0 || !arg.substring(0, dash).equals(String.valueOf(now.serial))) return;
        String what = arg.substring(dash + 1);
        switch (what) {
            case "back" -> run(player, now.page, now.page.back());
            case "next", "prev" -> {
                now.part = Math.floorMod(now.part + (what.equals("next") ? 1 : -1), parts(now.page));
                draw(player, now);
            }
            default -> {
                if (!what.matches("[cb]\\d{1,4}")) return;
                int index = Integer.parseInt(what.substring(1));
                List<?> all = what.charAt(0) == 'c' ? now.page.cards() : now.page.buttons();
                if (index < all.size()) run(player, now.page, what.charAt(0) == 'c' ? now.page.cards().get(index).click() : now.page.buttons().get(index).click());
            }
        }
    }

    private void run(Player player, MenuPage page, Consumer<Player> click) {
        if (click == null) return;
        try {
            click.accept(player);
        } catch (RuntimeException e) {
            ui.logger().log(Level.SEVERE, "A click in the menu '" + page.id() + "' failed", e);
        }
    }
}
