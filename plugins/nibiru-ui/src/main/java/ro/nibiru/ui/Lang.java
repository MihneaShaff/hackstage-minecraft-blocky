package ro.nibiru.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.file.YamlConfiguration;

/** Built-in texts. Keys missing from the server's copy fall back to the ones in the jar. */
record Lang(YamlConfiguration ro, YamlConfiguration en) {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    Component get(boolean romanian, String key, TagResolver... tags) {
        String text = (romanian ? ro : en).getString(key);   // getString(key, key) would skip the fallback from the jar
        return parse(text == null ? key : text, tags);
    }

    /** Only for texts from our own files. Anything a player typed goes in as a {@code Placeholder.unparsed}. */
    static Component parse(String text, TagResolver... tags) {
        return MM.deserialize(text, tags);
    }
}
