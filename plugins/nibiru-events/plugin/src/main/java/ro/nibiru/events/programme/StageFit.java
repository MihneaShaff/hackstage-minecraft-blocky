package ro.nibiru.events.programme;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ro.nibiru.events.api.show.Cue;
import ro.nibiru.events.api.show.Show;

/**
 * An act's show file names parts of a rig ({@code act-heads}, {@code act-sparks}...), not fixtures, so the act can play
 * on any stage: this puts in the fixtures of the stage it is on today. Cues for equipment the stage does not have fall
 * out, and so do, away from the main stage, the cues that name Arena A's own fixtures.
 */
final class StageFit {

    private static final String PART = "act-";
    /** Cue types that touch the whole server or Arena A. */
    private static final Set<String> MAIN_ONLY = Set.of("preset", "blackout", "screen", "fx", "time", "teleport", "command");

    private StageFit() {
    }

    static Show fit(Show show, ProgrammeSpec.Stage stage) {
        List<Cue> cues = new ArrayList<>();
        for (Cue cue : show.cues()) {
            if (cue.type().equals("fixture")) {
                List<String> targets = new ArrayList<>();
                for (String target : cue.strings("targets").isEmpty() ? cue.strings("target") : cue.strings("targets")) {
                    if (target.startsWith(PART)) targets.addAll(stage.rig().getOrDefault(target.substring(PART.length()), List.of()));
                    else if (stage.main()) targets.add(target);
                }
                if (targets.isEmpty()) continue;
                Map<String, Object> params = new LinkedHashMap<>(cue.params());
                params.remove("target");
                params.put("targets", targets);
                cues.add(new Cue(cue.atTick(), cue.type(), params));
            } else if (cue.params().containsKey("_music_ms")) {
                Map<String, Object> params = new LinkedHashMap<>(cue.params());
                params.put("anchor", stage.speaker());
                params.put("volume", stage.volume());
                cues.add(new Cue(cue.atTick(), cue.type(), params));
            } else if (stage.main() || !MAIN_ONLY.contains(cue.type())) {
                cues.add(cue);
            }
        }
        return new Show(show.id(), show.name(), show.durationTicks(), cues, show.trackId(), false);
    }
}
