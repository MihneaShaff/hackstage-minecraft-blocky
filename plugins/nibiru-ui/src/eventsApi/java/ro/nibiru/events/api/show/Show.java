package ro.nibiru.events.api.show;

import java.util.List;

public record Show(String id, String name, int durationTicks, List<Cue> cues, String trackId) {
}
