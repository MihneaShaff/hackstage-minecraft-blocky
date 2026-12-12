package ro.nibiru.events.api.show;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

public interface ShowService {
    Collection<Show> all();

    Optional<Show> get(String showId);

    ShowPlayback play(String showId, ShowAudience audience, Instant startsAt);

    Collection<ShowPlayback> active();

    void registerCueHandler(String type, CueHandler handler);
}
