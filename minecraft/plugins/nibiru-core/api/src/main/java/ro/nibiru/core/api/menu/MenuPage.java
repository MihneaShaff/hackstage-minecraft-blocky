package ro.nibiru.core.api.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Consumer;

/**
 * One page: a title, a grid of cards (it gets pages of its own when they don't fit) and a row of buttons.
 *
 * @param id      stable id, lowercase {@code a-z0-9_-}, for example {@code shop-hats}
 * @param title   big text at the top
 * @param text    a line or two under the title, or {@link Component#empty()}
 * @param cards   may be empty
 * @param buttons up to 5, drawn at the bottom
 * @param back    what Shift does; null closes the menu
 */
public record MenuPage(String id, Component title, Component text, List<MenuCard> cards, List<MenuButton> buttons,
                       Consumer<Player> back) {

    public MenuPage {
        if (!id.matches("[a-z0-9_-]{1,64}")) throw new IllegalArgumentException("Bad page id: " + id);
        if (buttons.size() > 5) throw new IllegalArgumentException("At most 5 buttons: " + id);
        cards = List.copyOf(cards);
        buttons = List.copyOf(buttons);
    }
}
