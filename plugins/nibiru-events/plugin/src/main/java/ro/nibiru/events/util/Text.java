package ro.nibiru.events.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import ro.nibiru.events.texts.TextRules;

/** Texte pentru jucatori, in format MiniMessage (https://docs.advntr.dev/minimessage/format.html). */
public final class Text {

    public static final String PREFIX = "<gradient:#ff4fd8:#7a5cff><b>NEBUNIRU</b></gradient> <dark_gray>»</dark_gray> ";

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    // Also covers messages from the stage module and older server-side YAML (and AI text in brand reports).
    public static String romanian(String text) {
        return text.replace('\u0103', 'a').replace('\u00e2', 'a').replace('\u00ee', 'i')
                .replace('\u0219', 's').replace('\u015f', 's').replace('\u021b', 't').replace('\u0163', 't')
                .replace('\u0102', 'A').replace('\u00c2', 'A').replace('\u00ce', 'I')
                .replace('\u0218', 'S').replace('\u015e', 'S').replace('\u021a', 'T').replace('\u0162', 'T');
    }

    private Text() {
    }

    public static Component mm(String text) {
        return MINI.deserialize(TextRules.plain(text));
    }

    /** MiniMessage cu {@code <player>} inlocuit cu numele jucatorului. */
    public static Component mm(String text, Player player) {
        return MINI.deserialize(TextRules.plain(text), TagResolver.resolver(Placeholder.unparsed("player", player.getName())));
    }

    public static Component prefixed(String text) {
        return MINI.deserialize(PREFIX + TextRules.plain(text));
    }

    /** Text from players or config shown inside our own MiniMessage, with its tags made harmless. */
    public static String escape(String text) {
        return text == null ? "" : MINI.escapeTags(text);
    }
}
