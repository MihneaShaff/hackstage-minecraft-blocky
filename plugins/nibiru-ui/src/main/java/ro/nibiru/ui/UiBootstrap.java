package ro.nibiru.ui;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.event.RegistryEvents;
import io.papermc.paper.registry.keys.tags.DialogTagKeys;
import io.papermc.paper.tag.TagEntry;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import ro.nibiru.ui.Action.Verb;

import java.util.List;

/**
 * Puts the menu on the client's Quick Actions key (G) and in the Esc menu. Those dialogs are registry data, the
 * same for everyone and fixed at start-up, so this is a small launcher into the real per-player menus. Its texts are
 * translation keys (pack/assets/ui/lang) with an English fallback for clients without the pack.
 */
public final class UiBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        var dialog = TypedKey.create(RegistryKey.DIALOG, Key.key("ui", "quick"));
        context.getLifecycleManager().registerEventHandler(RegistryEvents.compose(RegistryKey.DIALOG)
                .newHandler(event -> event.registry().register(dialog, builder -> Dialogs.fill(builder, launcher()))));
        context.getLifecycleManager().registerEventHandler(LifecycleEvents.TAGS.preFlatten(RegistryKey.DIALOG), event -> {
            var entry = List.of(TagEntry.valueEntry(dialog));
            event.registrar().addToTag(DialogTagKeys.QUICK_ACTIONS, entry);
            event.registrar().addToTag(DialogTagKeys.PAUSE_SCREEN_ADDITIONS, entry);
        });
    }

    static Screen launcher() {
        Component title = Component.text("NEBUNIRU WORLD", TextColor.color(0xFF5FB0), TextDecoration.BOLD);
        return new Screen("quick", title, List.of(), List.of(), List.of(
                button("menu", "Main menu", Action.of(Verb.OPEN, "hub")),
                button("warp", "Destinations", Action.of(Verb.OPEN, "warp")),
                button("programme", "Programme", Action.of(Verb.OPEN, "programme")),
                button("map", "Map", Action.of(Verb.OPEN, "map")),
                button("passport", "Passport", Action.of(Verb.OPEN, "passport"))), 1,
                button("close", "Close", Action.of(Verb.CLOSE)));
    }

    private static Screen.Button button(String key, String fallback, Action action) {
        return new Screen.Button(Component.translatable("ui.quick." + key, fallback), null, 200, action);
    }
}
