package ro.nibiru.events.api.event;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Definitia unui eveniment (ce se intampla), separata de rularile lui (cand se intampla).
 *
 * @param id          identificator unic, ex. {@code artist-reveal-demo}
 * @param displayName nume afisat jucatorilor (MiniMessage)
 * @param type        tipul evenimentului
 * @param showId      show-ul rulat cand evenimentul intra LIVE
 * @param venueZoneId zona in care se tine (publicul = jucatorii din zona)
 * @param brandId     brandul care sponsorizeaza, daca exista
 * @param warmup      cat dureaza pre-show-ul inainte de start
 * @param runs        rularile programate (un show poate rula de mai multe ori, pe fusuri diferite)
 */
public record NibiruEvent(
        String id,
        String displayName,
        EventType type,
        String showId,
        String venueZoneId,
        Optional<String> brandId,
        Duration warmup,
        List<EventRun> runs
) {
    public NibiruEvent {
        runs = List.copyOf(runs);
    }
}
