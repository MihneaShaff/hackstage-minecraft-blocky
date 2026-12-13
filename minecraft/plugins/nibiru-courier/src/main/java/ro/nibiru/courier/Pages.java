package ro.nibiru.courier;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import ro.nibiru.core.api.menu.MenuButton;
import ro.nibiru.core.api.menu.MenuCard;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.menu.Menus;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Opens a page full-screen through NibiruUI, or as one of Minecraft's own windows while NibiruUI can't. */
final class Pages {

    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(10)).build();

    private Pages() {
    }

    static void open(Player player, MenuPage page) {
        Menus.find().ifPresentOrElse(m -> m.open(player, page), () -> player.showDialog(window(page)));
    }

    static void close(Player player) {
        Menus.find().ifPresentOrElse(m -> m.close(player), player::closeDialog);
    }

    private static Dialog window(MenuPage page) {
        List<ActionButton> buttons = new ArrayList<>();
        for (MenuCard c : page.cards()) {
            Component label = c.badge().equals(Component.empty()) ? c.title()
                    : c.title().append(Component.text("  ")).append(c.badge());
            buttons.add(button(label, c.text(), 260, c.click()));
        }
        for (MenuButton b : page.buttons()) buttons.add(button(b.label(), null, 260, b.click()));
        ActionButton exit = button(Component.text(page.back() == null ? "Inchide" : "Inapoi"), null, 120, page.back());
        List<DialogBody> body = page.text().equals(Component.empty()) ? List.of() : List.of(DialogBody.plainMessage(page.text(), 260));
        DialogBase base = DialogBase.builder(page.title()).externalTitle(page.title()).canCloseWithEscape(true).pause(false)
                .afterAction(DialogBase.DialogAfterAction.CLOSE).body(body).build();
        return Dialog.create(f -> f.empty().base(base)
                .type(buttons.isEmpty() ? DialogType.notice(exit) : DialogType.multiAction(buttons, exit, 1)));
    }

    private static ActionButton button(Component label, Component hint, int width, Consumer<Player> click) {
        return ActionButton.create(label, hint, width, click == null ? null : DialogAction.customClick((view, who) -> {
            if (who instanceof Player p) click.accept(p);
        }, ONCE));
    }
}
