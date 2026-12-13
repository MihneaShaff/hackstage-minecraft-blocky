package ro.nibiru.food;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.menu.MenuPage;
import ro.nibiru.core.api.menu.Menus;

/** The same pages as plain game dialogs, while NibiruUI does not offer {@link Menus} on the server. */
final class DialogMenus implements Menus {
    private final Plugin plugin;
    private final Map<UUID, String> open = new HashMap<>();

    DialogMenus(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void open(Player player, MenuPage page) {
        var buttons = new ArrayList<ActionButton>();
        for (var card : page.cards()) {
            Component label = card.badge().equals(Component.empty()) ? card.title()
                    : card.title().append(Component.text("  ")).append(card.badge());
            buttons.add(button(card.enabled() ? label : label.color(NamedTextColor.DARK_GRAY), card.text(), 190, card.click()));
        }
        for (var b : page.buttons()) buttons.add(button(b.label(), null, 190, b.click()));
        Consumer<Player> back = page.back() == null ? this::close : page.back();
        var exit = button(Component.text(page.back() == null ? "Inchide" : "Inapoi"), null, 120, back);
        if (buttons.isEmpty()) buttons.add(exit);
        var body = page.text().equals(Component.empty()) ? List.<DialogBody>of() : List.<DialogBody>of(DialogBody.plainMessage(page.text(), 380));
        open.put(player.getUniqueId(), page.id());
        player.showDialog(Dialog.create(f -> f.empty().base(DialogBase.builder(page.title()).canCloseWithEscape(true).pause(false)
                .afterAction(DialogBase.DialogAfterAction.NONE).body(body).build()).type(DialogType.multiAction(buttons, exit, 2))));
    }

    private ActionButton button(Component label, Component hint, int width, Consumer<Player> click) {
        if (hint != null && hint.equals(Component.empty())) hint = null;
        return ActionButton.create(label, hint, width, click == null ? null : DialogAction.customClick((view, audience) -> {
            if (audience instanceof Player p) Bukkit.getScheduler().runTask(plugin, () -> {
                if (p.isOnline()) click.accept(p);
            });
        }, ClickCallback.Options.builder().uses(3).lifetime(Duration.ofMinutes(10)).build()));
    }

    @Override
    public void close(Player player) {
        if (open.remove(player.getUniqueId()) != null) player.closeDialog();
    }

    @Override
    public Optional<String> page(Player player) {
        return Optional.ofNullable(open.get(player.getUniqueId()));
    }

    void forget(Player player) {
        open.remove(player.getUniqueId());
    }
}
