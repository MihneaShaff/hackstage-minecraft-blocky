package ro.nibiru.events.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

/** Texte pentru jucatori, in format MiniMessage (https://docs.advntr.dev/minimessage/format.html). */
public final class Text {

    public static final String PREFIX = "<gradient:#ff4fd8:#7a5cff><b>NIBIRU</b></gradient> <dark_gray>»</dark_gray> ";

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private Text() {
    }

    public static Component mm(String text) {
        return MINI.deserialize(text);
    }

    /** MiniMessage cu {@code <player>} inlocuit cu numele jucatorului. */
    public static Component mm(String text, Player player) {
        return MINI.deserialize(text, TagResolver.resolver(Placeholder.unparsed("player", player.getName())));
    }

    public static Component prefixed(String text) {
        return MINI.deserialize(PREFIX + text);
    }

    /** Text from players or config shown inside our own MiniMessage, with its tags made harmless. */
    public static String escape(String text) {
        return text == null ? "" : MINI.escapeTags(text);
    }
}
