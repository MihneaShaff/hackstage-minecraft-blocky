package ro.nibiru.events.music;

import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ro.nibiru.events.api.music.BeatGrid;
import ro.nibiru.events.api.music.MusicService;
import ro.nibiru.events.api.music.Track;
import ro.nibiru.events.util.Durations;

/**
 * Citeste {@code tracks.yml}. Format (docs/MUSIC-SYNC.md):
 *
 * <pre>
 * tracks:
 *   demo-128:
 *     name: "Demo 128 BPM"
 *     sound: nibiru:music.demo_128
 *     bpm: 128
 *     offset: 0ms          # unde cade bara 1 in fisier
 *     beats-per-bar: 4
 *     length: 1m
 *     sections: {intro: 1, build: 9, drop: 17, outro: 25}
 * </pre>
 */
public final class SimpleMusicService implements MusicService {

    private final Logger logger;
    private final Map<String, String> artists = new LinkedHashMap<>();

    public Optional<String> artist(String id) {
        return Optional.ofNullable(artists.get(id));
    }
    private final Map<String, Track> tracks = new LinkedHashMap<>();

    public SimpleMusicService(Logger logger) {
        this.logger = logger;
    }

    public void load(File file) {
        tracks.clear();
        artists.clear();
        add(file);
    }

    /** More tracks on top of the loaded ones; an id that exists already stays as it is. */
    public void add(File file) {
        ConfigurationSection root = YamlConfiguration.loadConfiguration(file).getConfigurationSection("tracks");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                if (tracks.containsKey(id)) continue;
                try {
                    tracks.put(id, parse(id, root.getConfigurationSection(id)));
                    if (root.isString(id + ".artist")) artists.put(id, root.getString(id + ".artist"));
                } catch (RuntimeException e) {
                    logger.severe("Piesa '" + id + "' din " + file.getName() + " e invalida: " + e.getMessage());
                }
            }
        }
        logger.info("Piese incarcate: " + tracks.size());
    }

    static Track parse(String id, ConfigurationSection section) {
        if (section == null) {
            throw new IllegalArgumentException("lipseste definitia");
        }
        String sound = section.getString("sound");
        if (sound == null || sound.isBlank()) {
            throw new IllegalArgumentException("lipseste 'sound'");
        }
        Map<String, Integer> sections = new LinkedHashMap<>();
        ConfigurationSection rawSections = section.getConfigurationSection("sections");
        if (rawSections != null) {
            for (String name : rawSections.getKeys(false)) {
                sections.put(name.toLowerCase(java.util.Locale.ROOT), rawSections.getInt(name));
            }
        }
        long offsetMillis = section.contains("offset")
                ? Math.round(Durations.toMillis(section.get("offset")))
                : 0L;
        BeatGrid grid = new BeatGrid(section.getDouble("bpm", 120), offsetMillis,
                section.getInt("beats-per-bar", 4), sections);
        long length = section.contains("length") ? Math.round(Durations.toMillis(section.get("length"))) : 0L;
        return new Track(id, section.getString("name", id), sound, grid, length);
    }

    @Override
    public Collection<Track> tracks() {
        return Collections.unmodifiableCollection(tracks.values());
    }

    @Override
    public Optional<Track> track(String id) {
        return Optional.ofNullable(tracks.get(id));
    }
}
