package ro.nibiru.core.api.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

/**
 * Something to pick on a {@link MenuPage}.
 *
 * @param art     name of a picture in {@code plugins/nibiru-ui/art/cards/<art>.png} (48 x 48, hard pixels), or of an icon
 *                in {@code plugins/nibiru-ui/tools/icons.txt}; an unknown name shows a plain star
 * @param title   one short line
 * @param text    shown while the mouse is on the card
 * @param badge   small label on the card, usually the price or "OWNED"; {@link Component#empty()} for none
 * @param enabled false draws it grey; clicks still arrive, so you can say why it is locked
 * @param click   runs on the main thread; null for a card that only informs
 */
public record MenuCard(String art, Component title, Component text, Component badge, boolean enabled, Consumer<Player> click) {
}
