package ro.nibiru.events.api.show;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

public interface ShowService {

    Collection<Show> all();

    Optional<Show> get(String showId);

    void register(Show show);

    /**
     * Porneste un show. Cue-urile sunt legate de ceas, nu de tick-urile serverului:
     * daca serverul are lag, cue-urile intarziate ruleaza imediat ce se poate,
     * iar mai multe servere pornite cu acelasi {@code startsAt} raman sincronizate.
     */
    ShowPlayback play(String showId, ShowAudience audience, Instant startsAt);

    Collection<ShowPlayback> active();

    void registerCueHandler(String type, CueHandler handler);
}
