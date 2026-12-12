package ro.nibiru.events.api.show;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Un show complet: lista de cue-uri ordonata dupa timp.
 *
 * @param id            identificator, ex. {@code artist-reveal-demo}
 * @param name          nume afisat
 * @param durationTicks durata totala; dupa ea show-ul se opreste singur
 * @param cues          cue-urile, sortate dupa {@link Cue#atTick()}
 * @param trackId       piesa pe care e sincronizat show-ul (din tracks.yml), sau null
 */
public record Show(String id, String name, int durationTicks, List<Cue> cues, String trackId, boolean loop) {

    public Show(String id, String name, int durationTicks, List<Cue> cues, String trackId) {
        this(id, name, durationTicks, cues, trackId, false);
    }

    public Show {
        if (loop && durationTicks <= 0) throw new IllegalArgumentException("Empty loop");
        cues = cues.stream().sorted(Comparator.comparingInt(Cue::atTick)).toList();
    }

    public Show(String id, String name, int durationTicks, List<Cue> cues) {
        this(id, name, durationTicks, cues, null);
    }

    public Optional<String> track() {
        return Optional.ofNullable(trackId);
    }
}
