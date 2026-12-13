package ro.nibiru.shop;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;

/** Words and sounds for one player. */
final class Say {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private Say() {
    }

    static Component parse(String mini) {
        return MINI.deserialize(mini);
    }

    static String safe(String text) {
        return MINI.escapeTags(text);
    }

    static void chat(Player p, String mini) {
        p.sendMessage(parse("<gradient:#ff5fb0:#f5b014><b>NEBUNIRU Shop</b></gradient> <dark_gray>»</dark_gray> " + mini));
    }

    static void sound(Player p, String key, float volume, float pitch) {
        p.playSound(Sound.sound(Key.key(key), Sound.Source.MASTER, volume, pitch), Sound.Emitter.self());
    }
}
