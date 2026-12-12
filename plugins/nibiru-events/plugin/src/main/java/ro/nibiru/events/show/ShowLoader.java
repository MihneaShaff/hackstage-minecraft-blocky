package ro.nibiru.events.show;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ro.nibiru.events.api.music.BeatGrid;
import ro.nibiru.events.api.music.Track;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.Show;
import ro.nibiru.events.util.Durations;

/**
 * Citeste un show din YAML. Format (detalii in docs/SHOW-ENGINE.md si docs/MUSIC-SYNC.md):
 *
 * <pre>
 * id: pyro-demo
 * name: "Pyro pe muzica"
 * music:                 # optional: show sincronizat pe o piesa din tracks.yml
 *   track: demo-128
 *   at: 0:02             # cand porneste piesa, in timpul show-ului
 * cues:
 *   - at: 0:05           # timp absolut in show...
 *     type: fx
 *     effect: nibiru:flame_jet
 *     anchor: pyro_left
 *   - beat: drop 1.1     # ...sau pozitie muzicala (bar.beat.saisprezecime / sectiune)
 *     type: fixture
 *     target: flames
 *     action: fire
 *     pattern: chase
 *     repeat: 8          # optional: de cate ori
 *     every-beats: 0.5   # optional: la ce interval, in beat-uri (sau every: 0.5s)
 *     lead: 1.2s         # optional: porneste mai devreme (artificii care explodeaza pe beat)
 * </pre>
 *
 * <p>Pe langa parametrii din YAML, cue-urile primesc {@code _step} (al catelea pas dintr-un {@code repeat}),
 * {@code _beat_ms} (durata unui beat, daca show-ul are muzica) si {@code _lead_ms}.
 */
final class ShowLoader {

    private static final Set<String> RESERVED = Set.of("at", "beat", "type", "repeat", "every", "every-beats", "lead");
    private static final String METRONOME_SOUND = "minecraft:block.note_block.hat";

    private ShowLoader() {
    }

    static Show load(File file) {
        return load(file, id -> Optional.empty());
    }

    static Show load(File file, Function<String, Optional<Track>> tracks) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String fallbackId = file.getName().replaceFirst("\\.ya?ml$", "");
        String id = yaml.getString("id", fallbackId);
        String name = yaml.getString("name", id);

        List<Cue> cues = new ArrayList<>();
        Track track = null;
        double musicStartMs = 0;
        ConfigurationSection music = yaml.getConfigurationSection("music");
        if (music != null) {
            String trackId = music.getString("track", "");
            track = tracks.apply(trackId).orElseThrow(() ->
                    new IllegalArgumentException("Show-ul " + id + " foloseste piesa necunoscuta '" + trackId + "' (vezi tracks.yml)"));
            musicStartMs = music.contains("at") ? Durations.toMillis(music.get("at")) : 0;
            Map<String, Object> sound = new LinkedHashMap<>();
            sound.put("sound", track.sound());
            sound.put("_music_ms", musicStartMs);
            sound.put("source", music.getString("source", "record"));
            sound.put("volume", music.getDouble("volume", 1.0));
            cues.add(new Cue(tick(musicStartMs), "sound", sound));
            if (music.getBoolean("metronome", false)) {
                addMetronome(cues, track, musicStartMs);
            }
        }
        BeatGrid grid = track == null ? null : track.grid();
        double beatMs = grid == null ? 0 : grid.beatMillis();

        int index = 0;
        for (Map<?, ?> raw : yaml.getMapList("cues")) {
            index++;
            Object type = raw.get("type");
            Object at = raw.get("at");
            Object beat = raw.get("beat");
            if (type == null || (at == null && beat == null)) {
                throw new IllegalArgumentException("Cue #" + index + " din " + file.getName() + " nu are 'type' si 'at' (sau 'beat')");
            }
            double atMs;
            if (beat != null) {
                if (grid == null) {
                    throw new IllegalArgumentException("Cue #" + index + " din " + file.getName()
                            + " foloseste 'beat', dar show-ul nu are 'music: {track: ...}'");
                }
                atMs = musicStartMs + grid.millisAt(String.valueOf(beat));
            } else {
                atMs = Durations.toMillis(at);
            }
            double leadMs = raw.containsKey("lead") ? Durations.toMillis(raw.get("lead")) : 0;
            int repeat = raw.containsKey("repeat") ? Integer.parseInt(String.valueOf(raw.get("repeat"))) : 1;
            double everyMs = 0;
            if (raw.containsKey("every-beats")) {
                if (grid == null) {
                    throw new IllegalArgumentException("Cue #" + index + " din " + file.getName()
                            + " foloseste 'every-beats', dar show-ul nu are muzica");
                }
                everyMs = grid.beatsToMillis(Double.parseDouble(String.valueOf(raw.get("every-beats"))));
            } else if (raw.containsKey("every")) {
                everyMs = Durations.toMillis(raw.get("every"));
            }

            Map<String, Object> params = new LinkedHashMap<>();
            raw.forEach((key, value) -> {
                String k = String.valueOf(key);
                if (!RESERVED.contains(k) && value != null) {
                    params.put(k, value);
                }
            });
            if (beatMs > 0) {
                params.put("_beat_ms", beatMs);
            }
            if (leadMs > 0) {
                params.put("_lead_ms", leadMs);
            }
            int copies = Math.max(1, repeat);
            for (int i = 0; i < copies; i++) {
                Map<String, Object> stepParams = params;
                if (copies > 1) {
                    stepParams = new LinkedHashMap<>(params);
                    stepParams.put("_step", i);
                }
                // Fiecare pas e calculat din milisecunde, nu adunat din tick-uri rotunjite: fara drift pe 100 de beat-uri.
                cues.add(new Cue(Math.max(0, tick(atMs - leadMs + i * everyMs)), String.valueOf(type), stepParams));
            }
        }

        int lastCue = cues.stream().mapToInt(Cue::atTick).max().orElse(0);
        int duration = yaml.contains("duration") ? Durations.toTicks(yaml.get("duration")) : lastCue + 20;
        if (track != null && track.lengthMillis() > 0 && !yaml.contains("duration")) {
            duration = Math.max(duration, tick(musicStartMs + track.lengthMillis()));
        }
        return new Show(id, name, Math.max(duration, lastCue + 1), cues, track == null ? null : track.id(), yaml.getBoolean("loop"));
    }

    /** Un "tic" pe fiecare beat (mai ascutit pe primul beat din bara), ca sa verifici sincronizarea fara piesa finala. */
    private static void addMetronome(List<Cue> cues, Track track, double musicStartMs) {
        BeatGrid grid = track.grid();
        double length = track.lengthMillis() > 0 ? track.lengthMillis() : grid.barMillis() * 32;
        for (int beat = 0; ; beat++) {
            double ms = grid.offsetMillis() + grid.beatsToMillis(beat);
            // The downbeat at the exact end belongs to the next lap.
            if (ms >= length) {
                break;
            }
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("sound", METRONOME_SOUND);
            params.put("source", "master");
            params.put("volume", 0.7);
            params.put("pitch", beat % grid.beatsPerBar() == 0 ? 2.0 : 1.2);
            cues.add(new Cue(tick(musicStartMs + ms), "sound", params));
        }
    }

    private static int tick(double millis) {
        return (int) Math.round(millis / Durations.MILLIS_PER_TICK);
    }
}
