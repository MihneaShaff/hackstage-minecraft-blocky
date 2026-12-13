package ro.nibiru.events.openstage;

import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import ro.nibiru.events.util.Text;

/**
 * How a page reaches the player. With NibiruCore it is the core's full-screen menu ({@code ro.nibiru.events.core.CorePages});
 * without it, or while nobody draws menus, the same page as clickable chat lines.
 */
public interface Pages {

    /** Texts are MiniMessage. {@code badge} may be empty. */
    record Card(String art, String title, String text, String badge, boolean enabled, Consumer<Player> click) {
    }

    record Button(String label, Consumer<Player> click) {
    }

    record Page(String id, String title, String text, List<Card> cards, List<Button> buttons, Consumer<Player> back) {
    }

    /** False when this way of showing pages is not available now. */
    boolean open(Player player, Page page);

    void close(Player player);

    Pages CHAT = new Pages() {
        @Override
        public boolean open(Player player, Page page) {
            player.sendMessage(Component.empty());
            player.sendMessage(Text.prefixed("<white><b>" + page.title() + "</b></white> <gray>" + page.text().replace("\n", " ")));
            for (Card card : page.cards()) {
                Component line = Text.mm((card.enabled() ? "<#43e0ff>[" + card.title() + "]</#43e0ff>" : "<dark_gray>[" + card.title() + "]</dark_gray>")
                        + (card.badge().isEmpty() ? "" : " <#ffd05a>" + card.badge() + "</#ffd05a>") + " <gray>" + card.text().replace("\n", " "));
                player.sendMessage(card.click() == null ? line : line.clickEvent(click(player, card.click())));
            }
            Component row = Component.empty();
            for (Button button : page.buttons()) row = row.append(Text.mm("<#ff5fb0>[" + button.label() + "]</#ff5fb0> ").clickEvent(click(player, button.click())));
            if (!page.buttons().isEmpty()) player.sendMessage(row);
            return true;
        }

        private ClickEvent click(Player player, Consumer<Player> action) {
            return ClickEvent.callback(who -> {
                if (who == player && player.isOnline()) action.accept(player);
            }, ClickCallback.Options.builder().uses(1).lifetime(java.time.Duration.ofMinutes(5)).build());
        }

        @Override
        public void close(Player player) {
        }
    };
}
