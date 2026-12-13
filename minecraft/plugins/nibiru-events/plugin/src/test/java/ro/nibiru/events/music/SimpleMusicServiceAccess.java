package ro.nibiru.events.music;

import org.bukkit.configuration.ConfigurationSection;
import ro.nibiru.events.api.music.Track;

/** Acces din teste (alt pachet) la parsarea unei piese din tracks.yml. */
public final class SimpleMusicServiceAccess {

    private SimpleMusicServiceAccess() {
    }

    public static Track parse(String id, ConfigurationSection section) {
        return SimpleMusicService.parse(id, section);
    }
}
