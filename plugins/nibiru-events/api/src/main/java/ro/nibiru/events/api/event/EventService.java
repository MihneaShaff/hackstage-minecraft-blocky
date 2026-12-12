package ro.nibiru.events.api.event;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

public interface EventService {

    Collection<NibiruEvent> all();

    Optional<NibiruEvent> get(String eventId);

    /** Inregistreaza sau inlocuieste un eveniment. */
    void register(NibiruEvent event);

    /** Starea curenta a unei rulari, calculata din ceas. */
    EventState stateOf(String eventId, String runId);

    /** Adauga o rulare ad-hoc care incepe la momentul dat (ex. acum + 10s, pentru repetitii). */
    EventRun scheduleRun(String eventId, Instant startsAt);

    /** Opreste/anuleaza o rulare (si show-ul ei, daca e LIVE). */
    void cancelRun(String eventId, String runId);
}
