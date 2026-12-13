package ro.nibiru.events.core;

import java.util.Optional;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.menu.MenuButton;
import ro.nibiru.core.api.menu.MenuCard;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.menu.Menus;
import ro.nibiru.events.openstage.Pages;
import ro.nibiru.events.util.Text;

/** Our pages as the core's full-screen {@link Menus}, while some module draws them. */
final class CorePages implements Pages {

    @Override
    public boolean open(Player player, Page page) {
        Optional<Menus> menus = Menus.find();
        menus.ifPresent(m -> m.open(player, new MenuPage(page.id(), Text.mm(page.title()), Text.mm(page.text()),
                page.cards().stream().map(c -> new MenuCard(c.art(), Text.mm(c.title()), Text.mm(c.text()), Text.mm(c.badge()), c.enabled(), c.click())).toList(),
                page.buttons().stream().map(b -> new MenuButton(Text.mm(b.label()), b.click())).toList(), page.back())));
        return menus.isPresent();
    }

    @Override
    public void close(Player player) {
        Menus.find().ifPresent(m -> m.close(player));
    }
}
