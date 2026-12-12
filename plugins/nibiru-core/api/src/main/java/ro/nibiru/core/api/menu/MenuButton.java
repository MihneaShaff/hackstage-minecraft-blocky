package ro.nibiru.core.api.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

/** A button in the bottom row of a {@link MenuPage}. {@code click} runs on the main thread. */
public record MenuButton(Component label, Consumer<Player> click) {
}
