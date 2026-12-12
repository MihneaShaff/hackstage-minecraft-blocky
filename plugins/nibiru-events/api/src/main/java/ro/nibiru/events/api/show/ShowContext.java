package ro.nibiru.events.api.show;

import java.util.Optional;
import org.bukkit.Location;

/** Ce primeste un {@link CueHandler} cand ruleaza un cue. */
public interface ShowContext {

    ShowPlayback playback();

    ShowAudience audience();

    /** Locatia unei ancore din harta (definita in zones.yml). */
    Optional<Location> anchor(String anchorId);
}
